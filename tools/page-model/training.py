# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
How the page model is trained, for the gate and the export alike: pages of about the same length batched together, on
the GPU where PyTorch has one (Apple's MPS), the learning rate warming up over the first epoch and falling to zero by
the last, every page weighing the same in a batch's loss however many lines it has. Training one page at a time at a
fixed rate ended wherever the last pages happened to push it: two models trained alike differed by more than most
changes being judged.

A batch is capped by its lines as well as its pages, since a batch of long pages otherwise holds gigabytes of
activations, and on MPS the cache PyTorch keeps of them is emptied every few steps, with a ceiling on what it may take
(the watermark variables, set before `torch` is first imported): the machine it runs on is shared. With `checkpoint`,
the run is saved after every epoch and resumed from there, so a stopped run loses at most one epoch.

What ships, and what the gate judges, is an ensemble (`ensemble`): several models trained alike from consecutive seeds,
whose softmax the app averages (`model.probabilities`). Two seeds of one recipe lose different song lines, so their
mean loses about a third as many as either at the same threshold, which lowering one model's threshold does not match
without losing F1.
"""

import math
import os
import random
import time

os.environ.setdefault("PYTORCH_MPS_HIGH_WATERMARK_RATIO", "0.3")
os.environ.setdefault("PYTORCH_MPS_LOW_WATERMARK_RATIO", "0.2")

import torch  # noqa: E402
from torch import nn  # noqa: E402
from torch.nn.utils.rnn import pack_padded_sequence, pad_packed_sequence, pad_sequence  # noqa: E402

from model import PageModel  # noqa: E402

PAGES_A_BATCH = 32
LINES_A_BATCH = 3000
LEARNING_RATE = 3e-3


def device():
    return "mps" if torch.backends.mps.is_available() else "cpu"


def trimmed(characters):
    """
    A page's characters cut to its longest line and four buckets more: past a line's end the convolutions see only
    padding, so with two of them (a reach of three) the answer is the same as at the full width.
    """
    longest = int((characters > 0).sum(dim=1).max().item()) if len(characters) else 0
    return characters[:, : min(characters.shape[1], longest + 4)]


def forward_batch(model, pages):
    """`PageModel.forward` on several pages at once: the same arithmetic, each page's lines read by the GRU alone."""
    width = max(characters.shape[1] for characters, _ in pages)
    characters = torch.cat([nn.functional.pad(c, (0, width - c.shape[1])) for c, _ in pages])
    values = torch.cat([v for _, v in pages])
    mask = (characters > 0).unsqueeze(1)
    encoded = model.convolutions(model.embedding(characters).transpose(1, 2))
    pooled = encoded.masked_fill(~mask, -1e4).max(dim=2).values
    pooled = torch.where(mask.any(dim=2), pooled, torch.zeros_like(pooled))
    lines = model.line(torch.cat([pooled, values], dim=1))
    lengths = [len(c) for c, _ in pages]
    packed = pack_padded_sequence(pad_sequence(list(lines.split(lengths)), batch_first=True), torch.tensor(lengths), batch_first=True, enforce_sorted=False)
    sequence, _ = model.sequence(packed)
    sequence, _ = pad_packed_sequence(sequence, batch_first=True)
    return model.output(sequence)


def batches(prepared, rng):
    """Pages of about the same length together (shuffled a little, so batches differ every epoch), in a random order."""
    order = sorted(range(len(prepared)), key=lambda index: len(prepared[index][0]) * rng.uniform(0.8, 1.25))
    chunks, current, lines = [], [], 0
    for index in order:
        count = len(prepared[index][0])
        if current and (len(current) >= PAGES_A_BATCH or lines + count > LINES_A_BATCH):
            chunks.append(current)
            current, lines = [], 0
        current.append(index)
        lines += count
    if current:
        chunks.append(current)
    rng.shuffle(chunks)
    return chunks


def progress(message):
    print(message, flush=True)


def train(prepared, epochs, seed, weights, checkpoint=None, log=progress):
    """
    `prepared` is each training page's (characters, features, targets), as `gate.tensors` makes them; `weights` the
    labels' weights in the loss. Answers the trained model on the CPU, where the gate and the export read it.
    """
    on = device()
    torch.manual_seed(seed)
    rng = random.Random(seed)
    model = PageModel().to(on)
    optimizer = torch.optim.AdamW(model.parameters(), lr=LEARNING_RATE, weight_decay=1e-4)
    label_weights = weights.to(on)
    loss = nn.CrossEntropyLoss(weight=label_weights, ignore_index=-100, reduction="none")
    prepared = [(trimmed(c), v, t) for c, v, t in prepared if (t >= 0).sum() > 0]
    step, first, steps_an_epoch = 0, 0, None
    if checkpoint and os.path.isfile(checkpoint):
        state = torch.load(checkpoint, weights_only=False)
        model.load_state_dict(state["model"])
        optimizer.load_state_dict(state["optimizer"])
        rng.setstate(state["rng"])
        torch.set_rng_state(state["torch"])
        step, first, steps_an_epoch = state["step"], state["epoch"], state["stepsAnEpoch"]
        log(f"resumed after epoch {first}")
    for epoch in range(first, epochs):
        started = time.time()
        chunks = batches(prepared, rng)
        steps_an_epoch = steps_an_epoch or len(chunks)
        total = steps_an_epoch * epochs
        model.train()
        for chunk in chunks:
            rate = LEARNING_RATE * (step + 1) / steps_an_epoch if step < steps_an_epoch else \
                LEARNING_RATE * 0.5 * (1 + math.cos(math.pi * (step - steps_an_epoch) / max(1, total - steps_an_epoch)))
            for group in optimizer.param_groups:
                group["lr"] = rate
            items = [prepared[index] for index in chunk]
            logits = forward_batch(model, [(c.to(on), v.to(on)) for c, v, _ in items])
            targets = pad_sequence([t for _, _, t in items], batch_first=True, padding_value=-100).to(on)
            per_line = loss(logits.reshape(-1, logits.shape[-1]), targets.reshape(-1)).view(targets.shape)
            counted = label_weights[targets.clamp(min=0)] * (targets >= 0)
            value = (per_line.sum(dim=1) / counted.sum(dim=1).clamp(min=1e-6)).mean()
            optimizer.zero_grad()
            value.backward()
            nn.utils.clip_grad_norm_(model.parameters(), 1.0)
            optimizer.step()
            step += 1
            if on == "mps" and step % 10 == 0:
                torch.mps.empty_cache()
        log(f"epoch {epoch + 1}/{epochs}: {time.time() - started:.0f} s")
        if checkpoint:
            torch.save({"model": model.state_dict(), "optimizer": optimizer.state_dict(), "rng": rng.getstate(), "torch": torch.get_rng_state(),
                        "step": step, "epoch": epoch + 1, "stepsAnEpoch": steps_an_epoch}, checkpoint + ".tmp")
            os.replace(checkpoint + ".tmp", checkpoint)
    return model.cpu()


def ensemble(prepare, count, epochs, seed, weights, checkpoint=None, log=progress):
    """
    `count` models trained alike, the k-th on `prepare(seed + k)` (its pages, as `train` takes them) from `seed + k`.
    With `checkpoint`, the k-th saves its run as `<checkpoint>.<k>`, and a finished one's last save is kept as the trained
    model, so a stopped run trains again only the model it stopped in; `remove(checkpoint, count)` deletes them once what
    the models make is written. A checkpoint belongs to the command that wrote it: change the seed, the epochs, or the
    data, and delete it first.
    """
    models = []
    for k in range(count):
        path = f"{checkpoint}.{k}" if checkpoint else None
        state = torch.load(path, weights_only=False) if path and os.path.isfile(path) else None
        if state and state["epoch"] >= epochs:
            model = PageModel()
            model.load_state_dict(state["model"])
            log(f"model {k + 1}/{count}: trained already")
        else:
            log(f"model {k + 1}/{count}")
            model = train(prepare(seed + k), epochs, seed + k, weights, path, log)
        models.append(model.cpu())
    return models


def remove(checkpoint, count):
    for k in range(count):
        path = f"{checkpoint}.{k}"
        if os.path.isfile(path):
            os.remove(path)
