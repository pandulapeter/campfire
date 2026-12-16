/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
import React from "react";
import { AbsoluteFill, interpolate, spring, useCurrentFrame } from "remotion";
import { Backdrop, BAR, BEAT, C, Chip, Clip, fontFaces, Headline, SANS, Stage } from "./kit";
import { CloseUp, Everywhere, Groovebox, HEADLINE_EXIT, Import, KEYS, landing, Outro, phoneTop, Play, scene, TRACKS, Transpose } from "./Promo";

// The 30-second cut, over its own music (soundtrack-short.cho), in 4/4 at 160 BPM: a bar is as long as the long video's,
// a beat a quarter of it. Scenes it shares with the long one are that one's, told this music's frames.
const QUARTER = BAR / 4;

const S = {
  play: { from: 0, bars: 4 },
  groovebox: { from: 4 * BAR, bars: 3 },
  import: { from: 7 * BAR, bars: 4 },
  transpose: { from: 11 * BAR, bars: 2 },
  toolbox: { from: 13 * BAR, bars: 1 },
  setlist: { from: 14 * BAR, bars: 1 },
  everywhere: { from: 15 * BAR, bars: 2 },
  promises: { from: 17 * BAR, bars: 1 },
  outro: { from: 18 * BAR, bars: 2 },
};

/** The soundtrack's 20 bars: 1800 frames, 30 s. */
export const SHORT_DURATION = 20 * BAR;

const SHORT_TRACKS: typeof TRACKS = [...TRACKS.slice(0, 3), ["Banjo", "ic_chords", 910, 1730, 4]];

const SHORT_KEYS: typeof KEYS = [
  ["C", "key", 0],
  ["C♯", "+1", BEAT],
  ["D", "+2", BAR],
];

export const PromoShort: React.FC = () => (
  <AbsoluteFill style={{ background: C.bg }}>
    <style>{fontFaces}</style>
    <Backdrop />
    {scene(S.play, <Play clip="short-play" bars={S.play.bars} countedIn={QUARTER} nameAt={2.5 * BAR} chipsAt={1.5 * BAR} />)}
    {scene(S.groovebox, <Groovebox clip="short-groovebox" bars={S.groovebox.bars} every={BEAT} tracks={SHORT_TRACKS} />)}
    {scene(S.import, <Import bars={S.import.bars} sharedAt={1.5 * BAR} every={QUARTER} />)}
    {scene(S.transpose, <Transpose clip="short-transpose" bars={S.transpose.bars} keys={SHORT_KEYS} />)}
    {scene(S.toolbox, <Toolbox />)}
    {scene(S.setlist, <Setlist />)}
    {scene(S.everywhere, <Everywhere phoneAt={BAR + BEAT} />)}
    {scene(S.promises, <Promises />, false)}
    {scene(S.outro, <Outro playedAt={BAR} />, false)}
  </AbsoluteFill>
);

// ─── Bar 14: the Chords tab turned from the mandolin to the banjo, and the tools beside it ────

/** The clip changes its instrument on every bar line: started in the middle of the mandolin's bar, it does on the third beat. */
const MANDOLIN_FRAME = 1.5 * BAR;

const Toolbox: React.FC = () => (
  <AbsoluteFill>
    <Stage band={[590, 1830]}>
      <CloseUp enter="zoom">
        <Clip name="chords" startFrom={MANDOLIN_FRAME} />
      </CloseUp>
      <Chip at={landing(QUARTER)} x={200} y={1540} rotate={-5} color={C.orange} icon="ic_tuner" text="Tuner" size={48} />
      <Chip at={landing(2 * QUARTER)} x={810} y={1620} rotate={4} color={C.lilac} icon="ic_metronome_body" text="Metronome" size={48} />
      <Chip at={landing(3 * QUARTER)} x={330} y={1740} rotate={-3} color={C.orange} icon="ic_scales" text="Scales" size={48} />
    </Stage>
    <Headline band={[590, 1830]} deviceTop={phoneTop(1215)} at={0} step={6} lines={["Chord diagrams", "for your instrument."]} size={84} exitAt={BAR - HEADLINE_EXIT + 6} />
  </AbsoluteFill>
);

// ─── Bar 15: the setlist rearranged by a drag ─────────────────────────────────────────────────

/** Where the clip is started, so that the song it drags is dropped on the bar's third beat. */
const DRAG_FRAME = 36;

const Setlist: React.FC = () => (
  <AbsoluteFill>
    <Stage band={[590, 1830]}>
      <CloseUp rotate={-2} enter="right">
        <Clip name="setlist-reorder" startFrom={DRAG_FRAME} />
      </CloseUp>
      <Chip at={landing(QUARTER)} x={245} y={1560} color={C.orange} icon="ic_attachment_document" text="PDF export" size={46} rotate={-5} />
      <Chip at={landing(2 * QUARTER)} x={735} y={1700} color={C.lilac} icon="ic_link" text="Share links & QR codes" size={46} rotate={4} />
    </Stage>
    <Headline band={[590, 1830]} deviceTop={phoneTop(1215)} at={0} step={6} lines={["Setlists,", "ready for the stage."]} size={84} exitAt={BAR - HEADLINE_EXIT + 6} />
  </AbsoluteFill>
);

// ─── Bar 18: four promises, one a beat, each staying so that a second and a half is enough to read them ─

const Promises: React.FC = () => {
  const frame = useCurrentFrame();
  return (
    <Stage band={[440, 1480]} full>
      {["Free.", "No ads.", "No account.", "Offline."].map((word, i) => {
        const p = spring({ frame: frame - i * QUARTER + 2, fps: 60, config: { damping: 11, stiffness: 240, mass: 0.5 } });
        return (
          <div
            key={word}
            style={{ position: "absolute", left: 0, right: 0, top: 560 + i * 200, textAlign: "center", fontFamily: SANS, fontWeight: 700, fontSize: 160, lineHeight: 1.2, letterSpacing: -6, color: C.white, opacity: Math.min(1, p * 1.5), transform: `scale(${interpolate(p, [0, 1], [0.6, 1])})` }}
          >
            {word}
          </div>
        );
      })}
    </Stage>
  );
};
