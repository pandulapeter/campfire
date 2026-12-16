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
import { AbsoluteFill, Easing, Freeze, interpolate, Sequence, spring, useCurrentFrame } from "remotion";
import { ChristmasIcon } from "./christmas";
import {
  Backdrop,
  BAR,
  BEAT,
  C,
  Chip,
  CircleReveal,
  Clip,
  ease,
  fontFaces,
  HALF,
  Headline,
  MONO,
  Phone,
  pulse,
  SANS,
  Slate,
  Stage,
  Still,
  useFormat,
} from "./kit";
import { PAGE_WIDTH, SONG, SongSheet, WebPage } from "./WebPage";

// The cue sheet: every scene starts on a bar of the soundtrack (soundtrack.cho), 90 frames = 1.5 s each.
const S = {
  groovebox: { from: 0, bars: 4 },
  play: { from: 4 * BAR, bars: 3 },
  import: { from: 7 * BAR, bars: 4 },
  transpose: { from: 11 * BAR, bars: 2 },
  toolbox: { from: 13 * BAR, bars: 1 },
  setlist: { from: 14 * BAR, bars: 1 },
  everywhere: { from: 15 * BAR, bars: 2 },
  promises: { from: 17 * BAR, bars: 1 },
  outro: { from: 18 * BAR, bars: 2 },
};

/** The video is the soundtrack's 20 bars and nothing else: 1800 frames, 30 s. */
export const DURATION = 20 * BAR;

export const Promo: React.FC = () => (
  <AbsoluteFill style={{ background: C.bg }}>
    <style>{fontFaces}</style>
    <Backdrop />
    {scene(S.groovebox, <Groovebox />)}
    {scene(S.play, <Play />)}
    {scene(S.import, <Import />)}
    {scene(S.transpose, <Transpose />)}
    {scene(S.toolbox, <Toolbox />)}
    {scene(S.setlist, <Setlist />)}
    {scene(S.everywhere, <Everywhere />)}
    {scene(S.promises, <Promises />, false)}
    {scene(S.outro, <Outro />, false)}
  </AbsoluteFill>
);

/** How far into the next scene a scene's exit runs, under the next scene's devices coming in. */
const OVERLAP = 14;

const scene = (s: { from: number; bars: number }, content: React.ReactNode, exits = true) => (
  <Sequence from={s.from} durationInFrames={Math.round(s.bars * BAR) + (exits ? OVERLAP : 0)}>
    <Exit duration={Math.round(s.bars * BAR)} enabled={exits}>
      {content}
    </Exit>
  </Sequence>
);

/**
 * Every scene leaves from just before its end into the start of the next, pushed toward the viewer, blurred and faded,
 * while the next one's devices are already on their way in over it.
 */
const Exit: React.FC<{ duration: number; enabled: boolean; children: React.ReactNode }> = ({ duration, enabled, children }) => {
  const frame = useCurrentFrame();
  const t = enabled ? ease(frame, [duration - 6, duration + OVERLAP], [0, 1], Easing.in(Easing.quad)) : 0;
  return (
    <AbsoluteFill style={{ transform: `scale(${1 + t * 0.12})`, opacity: 1 - t, filter: t > 0 ? `blur(${t * 14}px)` : undefined }}>
      {children}
    </AbsoluteFill>
  );
};

type Enter = "bottom" | "top" | "left" | "right" | "zoom";

/**
 * Places a device centred on (x, y), springing in at [at] from the side [enter] names, or growing out of the middle,
 * with a slight turn as it lands. An [at] below zero has the device already on its way when the scene starts.
 */
const Place: React.FC<{ x?: number; y: number; at: number; rotate?: number; from?: number; scale?: number; enter?: Enter; children: React.ReactNode }> = ({
  x = 540,
  y,
  at,
  rotate = 0,
  from = 1100,
  scale = 1,
  enter = "bottom",
  children,
}) => {
  const frame = useCurrentFrame();
  const p = spring({ frame: frame - at, fps: 60, config: { damping: 15, stiffness: 90, mass: 0.9 } });
  const away = (1 - p) * from;
  const move = {
    bottom: `translateY(${away}px) rotate(${rotate + (1 - p) * 10}deg)`,
    top: `translateY(${-away}px) rotate(${rotate - (1 - p) * 10}deg)`,
    left: `translateX(${-away}px) rotate(${rotate - (1 - p) * 12}deg)`,
    right: `translateX(${away}px) rotate(${rotate + (1 - p) * 12}deg)`,
    zoom: `rotate(${rotate}deg) scale(${0.55 + 0.45 * p})`,
  }[enter];
  return (
    <div
      style={{
        position: "absolute",
        left: x,
        top: y,
        transform: `translate(-50%, -50%) ${move} scale(${scale})`,
        opacity: enter === "zoom" ? Math.min(1, p * 1.6) : p > 0.01 ? 1 : 0,
      }}
    >
      {children}
    </div>
  );
};

/** The top of a phone [height] tall, outlines included, that [Place] centres on [y]. */
const phoneTop = (y: number, height = 1180) => y - (height * 1.036) / 2;

/** The top of a tablet or laptop [width] wide that [Place] centres on [y], its laptop base included. */
const slateTop = (y: number, width: number, aspect: number, laptop = false) =>
  y - (width / aspect + width * (laptop ? 0.044 + 0.035 : 0.06)) / 2;

/**
 * A phone drawn close up, its top where [Place] puts a whole one's and its lower part running off the frame: for a scene
 * whose clip shows everything it has to in the screen's upper two thirds.
 */
const CloseUp: React.FC<{ y?: number; scale?: number; rotate?: number; enter?: Enter; children: React.ReactNode }> = ({ y = 1215, scale = 1.36, rotate = 0, enter, children }) => (
  <div style={{ position: "absolute", inset: 0, transform: `scale(${scale})`, transformOrigin: `540px ${phoneTop(y)}px` }}>
    <Place y={y} at={-6} rotate={rotate} enter={enter}>
      <Phone height={1180}>{children}</Phone>
    </Place>
  </div>
);

/** A chip's spring takes about five frames to be mostly there, so a chip meant to land on [frame] starts that early. */
const landing = (frame: number) => frame - 5;

/** How long before its scene's end a headline leaves. */
const HEADLINE_EXIT = 14;

// ─── Bars 1–4: the soundtrack's own style, a track unmuted a bar as the music brings it in ───

// What the clip unmutes one after another, a bar each (`PROMO_ENTRANCES` in Promo.kt): text, icon, x, y, rotation.
const TRACKS: [string, string, number, number, number][] = [
  ["Drums", "ic_metronome_body", 165, 1700, -4],
  ["Bass", "ic_sound", 400, 1760, 3],
  ["Guitar", "ic_tuner", 630, 1700, -3],
  ["Keys & bells", "ic_piano", 870, 1770, 4],
];

/** The phone is on screen from the first frame, which a feed may freeze on, and jumps a little on every beat. */
const Groovebox: React.FC = () => {
  const frame = useCurrentFrame();
  const kick = pulse(frame, Math.floor(frame / BEAT) * BEAT, 14);
  return (
    <AbsoluteFill>
      <Stage band={[590, 1830]}>
        <div style={{ position: "absolute", left: 540, top: 604, transform: `translateX(-50%) scale(${1.36 + kick * 0.008})`, transformOrigin: "50% 0" }}>
          <Phone height={1180}>
            <Clip name="groovebox" />
          </Phone>
        </div>
        {TRACKS.map(([text, icon, x, y, rotate], i) => (
          <Chip key={text} at={landing(i * BAR)} x={x} y={y} rotate={rotate} color={i % 2 ? C.green : C.gold} icon={icon} text={text} size={46} />
        ))}
      </Stage>
      <Headline band={[590, 1830]} deviceTop={604} at={-30} step={30 + BAR} lines={["Build a band,", "track by track."]} size={96} exitAt={S.groovebox.bars * BAR - HEADLINE_EXIT} />
    </AbsoluteFill>
  );
};

// ─── Bars 5–7: the song that style belongs to, its chords lit as they are heard ───────────────

const NAME_AT = BAR + HALF;

const Play: React.FC = () => {
  const format = useFormat();
  return (
    <AbsoluteFill>
      <Stage band={[590, 1830]}>
        <CloseUp enter="zoom">
          <Clip name="play" />
        </CloseUp>
        <Chip at={landing(BAR)} x={340} y={1600} color={C.gold} icon="ic_chords" text="Follows your chords" size={44} rotate={-4} />
        <Chip at={landing(2 * BAR)} x={745} y={1740} color={C.green} icon="ic_backing" text="22 built-in styles" size={44} rotate={4} />
      </Stage>
      <Headline band={[590, 1830]} deviceTop={604} at={0} step={BEAT} lines={["A songbook", "that plays along."]} size={96} exitAt={NAME_AT - HEADLINE_EXIT} />
      <Name at={NAME_AT} exitAt={S.play.bars * BAR - HEADLINE_EXIT} format={format} />
    </AbsoluteFill>
  );
};

/** The icon and the name where the headline was. */
const Name: React.FC<{ at: number; exitAt: number; format: ReturnType<typeof useFormat> }> = ({ at, exitAt, format }) => {
  const frame = useCurrentFrame();
  const icon = spring({ frame: frame - at + 4, fps: 60, config: { damping: 9, stiffness: 120, mass: 0.7 } });
  const exit = ease(frame, [exitAt, exitAt + 14], [0, 1], Easing.in(Easing.cubic));
  const place: React.CSSProperties = {
    portrait: { left: 0, width: 1080, top: 320, scale: "1" },
    square: { left: 0, width: 1080, top: 145, scale: "0.8" },
    landscape: { left: 0, width: 1000, top: 540, scale: "1" },
  }[format];
  return (
    <div style={{ position: "absolute", display: "flex", justifyContent: "center", alignItems: "center", gap: 34, height: 0, opacity: 1 - exit, translate: `0 ${-exit * 40}px`, ...place }}>
      <div style={{ transform: `scale(${icon}) rotate(${(1 - icon) * -40}deg)` }}>
        <ChristmasIcon size={160} />
      </div>
      <div style={{ fontFamily: SANS, fontWeight: 700, fontSize: 140, letterSpacing: -5, color: C.white }}>
        {"Campfire".split("").map((letter, i) => {
          const p = spring({ frame: frame - at - i * 2.4, fps: 60, config: { damping: 12, stiffness: 160, mass: 0.6 } });
          return (
            <span key={i} style={{ display: "inline-block", transform: `translateY(${(1 - p) * 60}px) scale(${0.6 + p * 0.4})`, opacity: p }}>
              {letter}
            </span>
          );
        })}
      </div>
    </div>
  );
};

// ─── Bars 8–11: a web page shared, and the song it holds open in the editor ──────────────────

// What else is brought in, beside the phone: text, icon, x, y, rotation.
const SOURCES: [string, string, number, number, number][] = [
  ["PDF & Word", "ic_attachment_document", 205, 1010, -4],
  ["Copied text", "ic_content_paste", 870, 1130, 4],
  ["Other songbook apps", "ic_songs", 285, 1270, -3],
  ["Zip archives", "ic_archive", 855, 1410, 4],
];

const SHARED_AT = BAR + HALF;
/** The song is in the phone, and the app opens it. */
const LANDED_AT = SHARED_AT + HALF;
const OPENED_AT = LANDED_AT - 18;
const PAGE_LEFT = 540 - PAGE_WIDTH / 2;
const PAGE_TOP = 620;

/**
 * The page is a browser's window of its own. Shared, it falls back as a phone comes up in front of it, and the song alone
 * lifts off it and settles into the phone, where the app opens it. The window is gone a moment after, and the phone comes
 * closer into its place.
 */
const Import: React.FC = () => {
  const frame = useCurrentFrame();
  const enter = spring({ frame: frame + 6, fps: 60, config: { damping: 15, stiffness: 90, mass: 0.9 } });
  const back = ease(frame, [SHARED_AT - 2, SHARED_AT + 34], [0, 1], Easing.inOut(Easing.cubic));
  const lift = ease(frame, [SHARED_AT - 12, SHARED_AT + 2], [0, 1], Easing.out(Easing.cubic));
  const fly = ease(frame, [SHARED_AT, LANDED_AT], [0, 1], Easing.inOut(Easing.cubic));
  const gone = ease(frame, [LANDED_AT - 12, LANDED_AT + 16], [0, 1], Easing.inOut(Easing.quad));
  const closer = ease(frame, [LANDED_AT - 12, LANDED_AT + 30], [0, 1], Easing.inOut(Easing.cubic));
  const sources = SHARED_AT + BAR;
  return (
    <AbsoluteFill>
      <Stage band={[590, 1830]}>
        <div style={{ position: "absolute", left: PAGE_LEFT, top: PAGE_TOP, transformOrigin: "50% 0", transform: `translateY(${(1 - enter) * 1100}px) rotate(${(1 - enter) * 8 - back * 3}deg) scale(${1 - back * 0.05 - gone * 0.12})`, opacity: 1 - gone }}>
          <WebPage sharedAt={SHARED_AT} />
        </div>
        <div style={{ position: "absolute", inset: 0, transform: `translateY(${-165 * closer}px) scale(${1.16 + 0.2 * closer})`, transformOrigin: `540px ${phoneTop(1380)}px` }}>
          <Place y={1380} at={SHARED_AT - 4} rotate={2} from={1300}>
            <Phone height={1180}>
              {frame < OPENED_AT ? (
                <Freeze frame={0}>
                  <Clip name="import" />
                </Freeze>
              ) : (
                <Sequence from={OPENED_AT} layout="none">
                  <Clip name="import" />
                </Sequence>
              )}
            </Phone>
          </Place>
        </div>
        {frame >= SHARED_AT - 12 && frame < LANDED_AT + 8 && (
          <div
            style={{
              position: "absolute",
              left: PAGE_LEFT + SONG.x,
              top: PAGE_TOP + SONG.y,
              borderRadius: 18,
              overflow: "hidden",
              border: `4px solid ${C.gold}`,
              margin: -4,
              transform: `translate(${fly * (540 - PAGE_LEFT - SONG.x - SONG.width / 2)}px, ${-18 * lift + fly * 150}px) rotate(${-3 * lift * (1 - fly)}deg) scale(${1 + 0.05 * lift - fly * 0.2})`,
              opacity: 1 - ease(frame, [LANDED_AT - 8, LANDED_AT + 8], [0, 1], Easing.linear),
            }}
          >
            <SongSheet />
          </div>
        )}
        {SOURCES.map(([text, icon, x, y, rotate], i) => (
          <Chip key={text} at={landing(sources + i * BEAT)} x={x} y={y} rotate={rotate} color={i % 2 ? C.green : C.gold} icon={icon} text={text} size={44} />
        ))}
      </Stage>
      <Headline band={[590, 1830]} deviceTop={PAGE_TOP} at={0} lines={["Found a carol", "on a website?"]} size={84} exitAt={SHARED_AT - HEADLINE_EXIT} />
      <Headline band={[590, 1830]} deviceTop={PAGE_TOP} at={SHARED_AT + 8} lines={["Share the page.", "Keep just the song."]} size={84} exitAt={S.import.bars * BAR - HEADLINE_EXIT} />
    </AbsoluteFill>
  );
};

// ─── Bars 12–13: the song transposed, and the music with it ───────────────────────────────────

/** The key the soundtrack is in, how far it has been moved, and the frame it gets there. */
const KEYS: [string, string, number][] = [
  ["C", "key", 0],
  ["C♯", "+1", 2 * BEAT],
  ["D", "+2", 3 * BEAT],
];

const Transpose: React.FC = () => {
  const frame = useCurrentFrame();
  const [chord, label, at] = KEYS[Math.max(0, KEYS.filter(([, , from]) => from <= frame).length - 1)];
  const kick = pulse(frame, at, 16);
  const p = spring({ frame: frame - at + 3, fps: 60, config: { damping: 10, stiffness: 220, mass: 0.5 } });
  return (
    <AbsoluteFill>
      <Stage band={[590, 1830]}>
        <Place y={1215} at={-6} rotate={2} enter="left">
          <Phone height={1180}>
            <Clip name="transpose" />
          </Phone>
        </Place>
        <div
          style={{
            position: "absolute",
            left: 770,
            top: 1380,
            transform: `translate(-50%, -50%) rotate(-4deg) scale(${(0.7 + 0.3 * p) * (1 + 0.06 * kick)})`,
            opacity: Math.min(1, p * 2),
            display: "flex",
            alignItems: "baseline",
            gap: 22,
            padding: "18px 44px",
            borderRadius: 999,
            background: C.chip,
            border: `2px solid ${C.gold}55`,
            fontFamily: SANS,
            fontWeight: 500,
            whiteSpace: "nowrap",
          }}
        >
          <span style={{ fontFamily: MONO, fontWeight: 700, fontSize: 120, color: C.gold, letterSpacing: -4 }}>{chord}</span>
          <span style={{ fontSize: 52, color: C.gold }}>{label}</span>
        </div>
      </Stage>
      <Headline band={[590, 1830]} deviceTop={phoneTop(1215)} at={0} step={BEAT} lines={["Change the key.", "The band follows."]} size={84} exitAt={S.transpose.bars * BAR - HEADLINE_EXIT} />
    </AbsoluteFill>
  );
};

// ─── Bar 14: the Chords tab turned from the ukulele to the keyboard, and the tools beside it ──

const Toolbox: React.FC = () => (
  <AbsoluteFill>
    <Stage band={[590, 1830]}>
      <CloseUp enter="zoom">
        <Clip name="chords" />
      </CloseUp>
      <Chip at={landing(BEAT)} x={200} y={1540} rotate={-5} color={C.gold} icon="ic_tuner" text="Tuner" size={48} />
      <Chip at={landing(2 * BEAT)} x={810} y={1620} rotate={4} color={C.green} icon="ic_metronome_body" text="Metronome" size={48} />
      <Chip at={landing(3 * BEAT)} x={330} y={1740} rotate={-3} color={C.gold} icon="ic_scales" text="Scales" size={48} />
    </Stage>
    <Headline band={[590, 1830]} deviceTop={604} at={0} step={6} lines={["Chord diagrams", "for your instrument."]} size={84} exitAt={BAR - HEADLINE_EXIT + 6} />
  </AbsoluteFill>
);

// ─── Bar 15: the setlist rearranged by a drag, the song dropped on the third beat ─────────────

const Setlist: React.FC = () => (
  <AbsoluteFill>
    <Stage band={[590, 1830]}>
      <CloseUp rotate={-2} enter="right">
        <Clip name="setlist-reorder" />
      </CloseUp>
      <Chip at={landing(BEAT)} x={245} y={1600} color={C.gold} icon="ic_attachment_document" text="PDF export" size={46} rotate={-5} />
      <Chip at={landing(2 * BEAT)} x={735} y={1730} color={C.green} icon="ic_link" text="Share links & QR codes" size={46} rotate={4} />
    </Stage>
    <Headline band={[590, 1830]} deviceTop={604} at={0} step={6} lines={["Setlists,", "ready for the party."]} size={84} exitAt={BAR - HEADLINE_EXIT + 6} />
  </AbsoluteFill>
);

// ─── Bars 16–17: every platform, and the light theme ──────────────────────────────────────────

// One thing on each half bar: the laptop, then the light theme sweeping across it, then the iPad, then the phone, the
// platforms' names running under them through the second bar.
const LIGHT_FROM = HALF;
const LIGHT_TO = LIGHT_FROM + 36;

const LAPTOP_ASPECT = 2000 / 1255;

const PLATFORMS = ["Android", "iOS", "iPadOS", "macOS", "Windows", "Linux", "Web"];

const Everywhere: React.FC = () => {
  const frame = useCurrentFrame();
  const t = ease(frame, [LIGHT_FROM, LIGHT_TO], [0, 1], Easing.out(Easing.cubic));
  return (
    <AbsoluteFill>
      <Stage band={[450, 1850]}>
      <Place x={540} y={760} at={-4} enter="top">
        <Slate width={860} aspect={LAPTOP_ASPECT} laptop light={t > 0.5}>
          <Still name="laptop-song-dark" />
          <CircleReveal from={LIGHT_FROM} to={LIGHT_TO + 6} x={430} y={270} easing={Easing.out(Easing.cubic)}>
            <Still name="laptop-song-light" />
          </CircleReveal>
        </Slate>
      </Place>
      <Place x={414} y={1250} at={landing(BAR) - 4} rotate={-4} enter="left">
        <Slate width={520} aspect={2064 / 2752} light>
          <Still name="ipad-portrait-song-light" />
        </Slate>
      </Place>
      <Place x={804} y={1270} at={landing(BAR + HALF) - 4} rotate={5} enter="right">
        <Phone height={580} aspect={1080 / 2424} light>
          <Still name="android-setlist-light" />
        </Phone>
      </Place>
      <div style={{ position: "absolute", top: 1760, left: 20, right: 20, display: "flex", justifyContent: "center", gap: 22 }}>
        {PLATFORMS.map((name, i) => {
          const p = spring({ frame: frame - BAR - i * 7.5 + 4, fps: 60, config: { damping: 12, stiffness: 180, mass: 0.6 } });
          return (
            <span key={name} style={{ fontFamily: SANS, fontWeight: 500, fontSize: 40, color: C.white, opacity: p, transform: `translateY(${(1 - p) * 30}px)`, display: "inline-block" }}>
              {name}
            </span>
          );
        })}
      </div>
      </Stage>
      <Headline band={[450, 1850]} deviceTop={slateTop(760, 860, LAPTOP_ASPECT, true)} at={0} lines={["On every device", "you own."]} size={84} exitAt={2 * BAR - HEADLINE_EXIT} />
    </AbsoluteFill>
  );
};

// ─── Bar 18: four promises, one on each of the music's stabs, each staying so that they can be read ─

const Promises: React.FC = () => {
  const frame = useCurrentFrame();
  return (
    <Stage band={[440, 1480]} full>
      {["Free.", "No ads.", "No account.", "Offline."].map((word, i) => {
        const p = spring({ frame: frame - i * BEAT + 2, fps: 60, config: { damping: 11, stiffness: 240, mass: 0.5 } });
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

// ─── Bars 19–20: the name and the address, then the greeting and who played the music on the last chord ─

const Outro: React.FC = () => {
  const frame = useCurrentFrame();
  const arrive = (at: number, damping = 13) => spring({ frame: frame - at, fps: 60, config: { damping, stiffness: 150, mass: 0.7 } });
  const icon = arrive(0, 10);
  const name = arrive(0);
  const url = arrive(HALF);
  const last = arrive(BAR);
  const line: React.CSSProperties = { position: "absolute", left: 0, right: 0, textAlign: "center", fontFamily: SANS, color: C.white };
  return (
    <Stage band={[280, 1520]} full>
      <div style={{ ...line, top: 400, fontSize: 92, letterSpacing: -4.6, opacity: last, transform: `translateY(${(1 - last) * 40}px)` }}>Merry Christmas!</div>
      <div style={{ position: "absolute", left: 540, top: 780, transform: `translate(-50%, -50%) scale(${icon})` }}>
        <ChristmasIcon size={330} />
      </div>
      <div style={{ ...line, top: 980, fontWeight: 700, fontSize: 150, letterSpacing: -5, opacity: name, transform: `translateY(${(1 - name) * 50}px)` }}>Campfire</div>
      <div style={{ ...line, top: 1170, fontWeight: 700, fontSize: 56, transform: `scale(${url})` }}>campfire-songbook.com</div>
      <div style={{ ...line, top: 1330, fontSize: 46, lineHeight: 1.3, color: C.softWhite, opacity: last, transform: `translateY(${(1 - last) * 30}px)` }}>
        Every note you just heard
        <br />
        was played by Campfire.
      </div>
    </Stage>
  );
};
