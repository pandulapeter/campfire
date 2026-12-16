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
import { AbsoluteFill, Easing, Img, interpolate, Sequence, spring, staticFile, useCurrentFrame } from "remotion";
import {
  Backdrop,
  BAR,
  BEAT,
  beat,
  C,
  Chip,
  CircleReveal,
  Clip,
  ease,
  EIGHTH,
  fontFaces,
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
import { WebPage } from "./WebPage";

// The cue sheet: every scene starts on a bar of the soundtrack (soundtrack.cho), 90 frames = 1.5 s each.
const S = {
  play: { from: 0, bars: 5 },
  groovebox: { from: 5 * BAR, bars: 6 },
  import: { from: 11 * BAR, bars: 5 },
  transpose: { from: 16 * BAR, bars: 4 },
  chords: { from: 20 * BAR, bars: 4 },
  tuner: { from: 24 * BAR, bars: 2 },
  metronome: { from: 26 * BAR, bars: 2 },
  setlist: { from: 28 * BAR, bars: 2 },
  export: { from: 30 * BAR, bars: 2 },
  everywhere: { from: 32 * BAR, bars: 2 },
  values: { from: 34 * BAR, bars: 2 },
  outro: { from: 36 * BAR, bars: 3 },
};

/** The video is the soundtrack's 39 bars and nothing else: 3510 frames, 58.5 s. */
export const DURATION = 39 * BAR;

export const Promo: React.FC = () => (
  <AbsoluteFill style={{ background: C.bg }}>
    <style>{fontFaces}</style>
    <Backdrop />
    {scene(S.play, <Play />)}
    {scene(S.groovebox, <Groovebox />)}
    {scene(S.import, <Import />)}
    {scene(S.transpose, <Transpose />)}
    {scene(S.chords, <Chords />)}
    {scene(S.tuner, <Tuner />)}
    {scene(S.metronome, <Metronome />)}
    {scene(S.setlist, <Setlist />)}
    {scene(S.export, <Export />)}
    {scene(S.everywhere, <Everywhere />)}
    {scene(S.values, <Values />, false)}
    {scene(S.outro, <Outro />, false)}
  </AbsoluteFill>
);

/** How far into the next scene a scene's exit runs, under the next scene's devices coming in. */
const OVERLAP = 14;

export const scene = (s: { from: number; bars: number }, content: React.ReactNode, exits = true) => (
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
export const Place: React.FC<{ x?: number; y: number; at: number; rotate?: number; from?: number; scale?: number; enter?: Enter; children: React.ReactNode }> = ({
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
export const phoneTop = (y: number, height = 1180) => y - (height * 1.036) / 2;

/** The top of a tablet or laptop [width] wide that [Place] centres on [y], its laptop base included. */
const slateTop = (y: number, width: number, aspect: number, laptop = false) =>
  y - (width / aspect + width * (laptop ? 0.044 + 0.035 : 0.06)) / 2;

/**
 * A phone drawn close up, its top where [Place] puts a whole one's and its lower part running off the frame: for a scene
 * whose clip shows everything it has to in the screen's upper two thirds.
 */
export const CloseUp: React.FC<{ y?: number; scale?: number; rotate?: number; enter?: Enter; children: React.ReactNode }> = ({ y = 1215, scale = 1.36, rotate = 0, enter, children }) => (
  <div style={{ position: "absolute", inset: 0, transform: `scale(${scale})`, transformOrigin: `540px ${phoneTop(y)}px` }}>
    <Place y={y} at={-6} rotate={rotate} enter={enter}>
      <Phone height={1180}>{children}</Phone>
    </Place>
  </div>
);

/** A chip's spring takes about five frames to be mostly there, so a chip meant to land on [frame] starts that early. */
export const landing = (frame: number) => frame - 5;

/** How long before its scene's end a headline leaves. */
export const HEADLINE_EXIT = 14;

// ─── Bars 1–5: a song's backing played, counted in and then coming in with the band ───────────

/**
 * The phone is on screen from the first frame, which a feed may freeze on, close up while the app counts in, and lands on
 * the second bar's downbeat with the band. The headline is finished by that downbeat, and gives way to the app's name.
 * [countedIn] is the frames between two clicks of the count-in.
 */
export const Play: React.FC<{ clip?: string; bars?: number; countedIn?: number; nameAt?: number; chipsAt?: number }> = ({
  clip = "play",
  bars = S.play.bars,
  countedIn = EIGHTH,
  nameAt = 3 * BAR,
  chipsAt = 2 * BAR,
}) => {
  const frame = useCurrentFrame();
  const format = useFormat();
  const land = spring({ frame: frame - BAR + 4, fps: 60, config: { damping: 13, stiffness: 170, mass: 0.8 } });
  const scale = interpolate(land, [0, 1], [1.1 + 0.08 * (frame / BAR), 1.36]);
  const kick = frame < BAR ? pulse(frame, Math.floor(frame / countedIn) * countedIn, 14) : 0;
  return (
    <AbsoluteFill>
      <Stage band={[590, 1830]}>
        <div style={{ position: "absolute", left: 540, top: 600, transform: `translateX(-50%) scale(${scale + kick * 0.008})`, transformOrigin: "50% 0" }}>
          <Phone height={1180}>
            <Clip name={clip} />
          </Phone>
        </div>
        <Chip at={landing(chipsAt)} x={380} y={1530} color={C.orange} icon="ic_backing" text="Drums, bass, guitar, and keys" size={44} rotate={-4} />
        <Chip at={landing(chipsAt + BEAT)} x={760} y={1700} color={C.lilac} icon="ic_chords" text="Follows your chords" size={44} rotate={4} />
      </Stage>
      <Headline band={[590, 1830]} deviceTop={600} at={-30} step={BAR + 24} lines={["A songbook", "that plays along."]} size={96} exitAt={nameAt - HEADLINE_EXIT} />
      <Name at={nameAt} exitAt={bars * BAR - HEADLINE_EXIT} format={format} />
    </AbsoluteFill>
  );
};

/** The icon and the name where the headline was. */
const Name: React.FC<{ at: number; exitAt: number; format: ReturnType<typeof useFormat> }> = ({ at, exitAt, format }) => {
  const frame = useCurrentFrame();
  const icon = spring({ frame: frame - at + 4, fps: 60, config: { damping: 9, stiffness: 120, mass: 0.7 } });
  const exit = ease(frame, [exitAt, exitAt + 14], [0, 1], Easing.in(Easing.cubic));
  const place: React.CSSProperties = {
    portrait: { left: 0, width: 1080, top: 300, scale: "1" },
    square: { left: 0, width: 1080, top: 125, scale: "0.8" },
    landscape: { left: 0, width: 1000, top: 540, scale: "1" },
  }[format];
  return (
    <div style={{ position: "absolute", display: "flex", justifyContent: "center", alignItems: "center", gap: 34, height: 0, opacity: 1 - exit, translate: `0 ${-exit * 40}px`, ...place }}>
      <Img src={staticFile("icons/app_icon.png")} style={{ width: 160, height: 160, transform: `scale(${icon}) rotate(${(1 - icon) * -40}deg)` }} />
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

// ─── Bars 6–11: a style built a track at a time, each heard as it comes in ────────────────────

// What the clip unmutes one after another, a bar each: text, icon, x, y, rotation.
export const TRACKS: [string, string, number, number, number][] = [
  ["Drums", "ic_metronome_body", 165, 1680, -4],
  ["Bass", "ic_sound", 413, 1730, 3],
  ["Guitar", "ic_tuner", 655, 1680, -3],
  ["Organ", "ic_piano", 910, 1730, 4],
];

export const Groovebox: React.FC<{ clip?: string; bars?: number; every?: number; tracks?: typeof TRACKS }> = ({ clip = "groovebox", bars = S.groovebox.bars, every = BAR, tracks = TRACKS }) => {
  const turn = tracks.length * every;
  return (
    <AbsoluteFill>
      <Stage band={[590, 1830]}>
        <CloseUp enter="zoom">
          <Clip name={clip} />
        </CloseUp>
        {tracks.map(([text, icon, x, y, rotate], i) => (
          <Chip key={text} at={landing(i * every)} x={x} y={y} rotate={rotate} color={i % 2 ? C.lilac : C.orange} icon={icon} text={text} size={46} exitAt={turn - 10 + i * 3} />
        ))}
        <Chip at={landing(turn + every / 2)} x={300} y={1650} color={C.orange} icon="ic_backing" text="22 built-in styles" size={44} rotate={-4} />
        <Chip at={landing(turn + every)} x={760} y={1770} color={C.lilac} icon="ic_edit" text="Or make your own" size={44} rotate={4} />
      </Stage>
      <Headline band={[590, 1830]} deviceTop={phoneTop(1215)} at={0} lines={["Build a band,", "track by track."]} size={84} exitAt={turn - HEADLINE_EXIT} />
      <Headline band={[590, 1830]} deviceTop={phoneTop(1215)} at={turn} step={every / 2} lines={["A backing for", "every song."]} size={84} exitAt={bars * BAR - HEADLINE_EXIT} />
    </AbsoluteFill>
  );
};

// ─── Bars 12–16: a web page shared, and the song it holds open in the editor ──────────────────

// What else is brought in, beside the phone: text, icon, x, y, rotation.
const SOURCES: [string, string, number, number, number][] = [
  ["PDF & Word", "ic_attachment_document", 215, 860, -4],
  ["Copied text", "ic_content_paste", 860, 960, 4],
  ["Other songbook apps", "ic_songs", 300, 1090, -3],
  ["Zip archives", "ic_archive", 840, 1210, 4],
];

/** The page is shared at [sharedAt], where the app takes its place; the other sources land from a bar later, [every] frames apart. */
export const Import: React.FC<{ bars?: number; sharedAt?: number; every?: number }> = ({ bars = S.import.bars, sharedAt = 2 * BAR, every = BEAT }) => {
  const frame = useCurrentFrame();
  const t = ease(frame, [sharedAt - 4, sharedAt + 22], [0, 1], Easing.inOut(Easing.cubic));
  return (
    <AbsoluteFill>
      <Stage band={[590, 1830]}>
        <CloseUp rotate={1.5}>
            <div style={{ position: "absolute", inset: 0, translate: `${-30 * t}% 0` }}>
              <WebPage sharedAt={sharedAt} />
            </div>
            <div style={{ position: "absolute", inset: 0, translate: `${100 * (1 - t)}% 0` }}>
              <Sequence from={sharedAt} layout="none">
                <Clip name="import" />
              </Sequence>
            </div>
        </CloseUp>
        {SOURCES.map(([text, icon, x, y, rotate], i) => (
          <Chip key={text} at={landing(sharedAt + BAR + i * every)} x={x} y={y} rotate={rotate} color={i % 2 ? C.lilac : C.orange} icon={icon} text={text} size={44} />
        ))}
      </Stage>
      <Headline band={[590, 1830]} deviceTop={phoneTop(1215)} at={0} lines={["Found a song", "on a website?"]} size={84} exitAt={sharedAt - HEADLINE_EXIT} />
      <Headline band={[590, 1830]} deviceTop={phoneTop(1215)} at={sharedAt + 8} lines={["Share the page.", "Keep just the song."]} size={84} exitAt={bars * BAR - HEADLINE_EXIT} />
    </AbsoluteFill>
  );
};

// ─── Bars 17–20: the song transposed, and the music with it ───────────────────────────────────

/** The song's first chord in each of the scene's bars, as the soundtrack plays it, how far it has been moved, and the frame. */
export const KEYS: [string, string, number][] = [
  ["Am", "key", 0],
  ["A♯m", "+1", BAR],
  ["Bm", "+2", 2 * BAR],
  ["Cm", "+3", 3 * BAR],
];

export const Transpose: React.FC<{ clip?: string; bars?: number; keys?: typeof KEYS }> = ({ clip = "transpose", bars = S.transpose.bars, keys = KEYS }) => {
  const frame = useCurrentFrame();
  const [chord, label, at] = keys[Math.max(0, keys.filter(([, , from]) => from <= frame).length - 1)];
  const kick = pulse(frame, at, 16);
  const p = spring({ frame: frame - at + 3, fps: 60, config: { damping: 10, stiffness: 220, mass: 0.5 } });
  return (
    <AbsoluteFill>
      <Stage band={[590, 1830]}>
        <Place y={1215} at={-6} rotate={2} enter="left">
          <Phone height={1180}>
            <Clip name={clip} />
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
            background: "rgba(33,30,41,0.94)",
            border: `2px solid ${C.lilac}55`,
            fontFamily: SANS,
            fontWeight: 500,
            whiteSpace: "nowrap",
          }}
        >
          <span style={{ fontFamily: MONO, fontWeight: 700, fontSize: 120, color: C.lilac, letterSpacing: -4 }}>{chord}</span>
          <span style={{ fontSize: 52, color: C.lilac }}>{label}</span>
        </div>
      </Stage>
      <Headline band={[590, 1830]} deviceTop={phoneTop(1215)} at={0} step={EIGHTH} lines={["Change the key.", "The band follows."]} size={84} exitAt={bars * BAR - HEADLINE_EXIT} />
    </AbsoluteFill>
  );
};

// ─── Bars 21–24: the Chords tab on four instruments, each the one that plays ──────────────────

const INSTRUMENTS: [string, number, number, number][] = [
  ["Ukulele", 185, 820, -6],
  ["Mandolin", 890, 1020, 5],
  ["Banjo", 180, 1300, 4],
  ["Keyboard", 890, 1500, -5],
];

const Chords: React.FC = () => (
  <AbsoluteFill>
    <Stage band={[590, 1830]}>
      <CloseUp enter="zoom">
        <Clip name="chords" />
      </CloseUp>
      {INSTRUMENTS.map(([text, x, y, rotate], i) => (
        <Chip key={text} at={landing(i * BAR)} x={x} y={y} rotate={rotate} color={i % 2 ? C.orange : C.lilac} icon="ic_chords" text={text} size={46} />
      ))}
      <Chip at={landing(3 * BAR + BEAT)} x={235} y={1690} rotate={-4} color={C.orange} icon="ic_scales" text="Scales, too" size={46} />
    </Stage>
    <Headline band={[590, 1830]} deviceTop={phoneTop(1215)} at={0} lines={["Chord diagrams", "for your instrument."]} size={84} exitAt={4 * BAR - HEADLINE_EXIT} />
  </AbsoluteFill>
);

// ─── Bars 25–26: the tuner, its string plucked into tune ──────────────────────────────────────

const Tuner: React.FC = () => {
  const frame = useCurrentFrame();
  // The fourth pluck is the one in tune.
  const at = 3 * BEAT;
  const inTune = pulse(frame, at, 40);
  return (
    <AbsoluteFill>
      <Stage band={[580, 1880]}>
        <div
          style={{
            position: "absolute",
            left: 540,
            top: 820,
            width: 900,
            height: 900,
            transform: `translate(-50%, -50%) scale(${0.4 + (1 - inTune) * 1.2})`,
            borderRadius: 999,
            border: `8px solid ${C.white}`,
            opacity: inTune,
          }}
        />
        <CloseUp enter="top">
          <Clip name="tuner" />
        </CloseUp>
        <Chip at={landing(BEAT)} x={300} y={1560} color={C.lilac} icon="ic_tuner" text="Chromatic tuner" size={44} rotate={-4} />
        <Chip at={landing(2 * BEAT)} x={760} y={1730} color={C.orange} icon="ic_tune" text="Alternate tunings" size={44} rotate={4} />
      </Stage>
      <Headline band={[580, 1880]} deviceTop={phoneTop(1280)} at={0} lines={["A tuner,", "built right in."]} size={84} exitAt={2 * BAR - HEADLINE_EXIT} />
    </AbsoluteFill>
  );
};

// ─── Bars 27–28: the metronome, clicking in the soundtrack ────────────────────────────────────

const Metronome: React.FC = () => {
  return (
    <AbsoluteFill>
      <Stage band={[590, 1830]}>
        <CloseUp rotate={-2}>
          <Clip name="metronome" />
        </CloseUp>
        <Chip at={landing(BEAT)} x={230} y={1560} color={C.orange} icon="ic_tap_tempo" text="Tap tempo" size={44} rotate={-4} />
        <Chip at={landing(BAR)} x={750} y={1730} color={C.lilac} icon="ic_clock" text="Any time signature" size={44} rotate={4} />
      </Stage>
      <Headline band={[590, 1830]} deviceTop={phoneTop(1215)} at={0} lines={["A metronome that", "knows every song."]} size={84} exitAt={2 * BAR - HEADLINE_EXIT} />
    </AbsoluteFill>
  );
};

// ─── Bars 29–30: a setlist rearranged by a drag ───────────────────────────────────────────────

const Setlist: React.FC = () => (
  <AbsoluteFill>
    <Stage band={[590, 1830]}>
      <CloseUp rotate={-2} enter="right">
        <Clip name="setlist-reorder" />
      </CloseUp>
      <Chip at={landing(BEAT)} x={770} y={1700} color={C.lilac} icon="ic_drag_handle" text="Drag to reorder" size={44} rotate={5} />
      <Chip at={landing(BAR)} x={245} y={665} color={C.orange} icon="ic_calendar" text="Countdown" size={44} rotate={-5} />
    </Stage>
    <Headline band={[590, 1830]} deviceTop={phoneTop(1215)} at={0} lines={["Setlists,", "ready for the stage."]} size={84} exitAt={2 * BAR - HEADLINE_EXIT} />
  </AbsoluteFill>
);

// ─── Bars 31–32: printed, or sent to the band ─────────────────────────────────────────────────

const Export: React.FC = () => (
  <AbsoluteFill>
    <Stage band={[590, 1830]}>
      <Place y={1215} at={-6} rotate={3} enter="left">
        <Phone height={1180}>
          <Clip name="export" />
        </Phone>
      </Place>
      <Chip at={landing(BEAT)} x={245} y={1660} color={C.orange} icon="ic_setlists" text="Whole setlists" size={44} rotate={-5} />
      <Chip at={landing(BAR)} x={735} y={800} color={C.lilac} icon="ic_link" text="Share links & QR codes" size={44} rotate={4} />
    </Stage>
    <Headline band={[590, 1830]} deviceTop={phoneTop(1215)} at={0} lines={["Print it, or send it", "to the band."]} size={84} exitAt={2 * BAR - HEADLINE_EXIT} />
  </AbsoluteFill>
);

// ─── Bars 33–34: every platform, and the light theme ──────────────────────────────────────────

// One thing on each half bar: the laptop, then the light theme sweeping across it, then the iPad, then the phone, the
// platforms' names running under them through the second bar.
const LIGHT_FROM = BEAT;
const LIGHT_TO = LIGHT_FROM + 36;

const LAPTOP_ASPECT = 2000 / 1255;

const PLATFORMS = ["Android", "iOS", "iPadOS", "macOS", "Windows", "Linux", "Web"];

export const Everywhere: React.FC<{ phoneAt?: number }> = ({ phoneAt = BAR + 2 * EIGHTH }) => {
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
      <Place x={804} y={1270} at={landing(phoneAt) - 4} rotate={5} enter="right">
        <Phone height={580} light>
          <Still name="android-songs-light" />
        </Phone>
      </Place>
      <div style={{ position: "absolute", top: 1760, left: 20, right: 20, display: "flex", justifyContent: "center", gap: 22 }}>
        {PLATFORMS.map((name, i) => {
          const p = spring({ frame: frame - BAR - (i * EIGHTH) / 2 + 4, fps: 60, config: { damping: 12, stiffness: 180, mass: 0.6 } });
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

// ─── Bars 35–36: four promises, one on each of the music's four stabs ────────────────────────

const Values: React.FC = () => {
  const frame = useCurrentFrame();
  const words = ["Free.", "No ads.", "No account.", "Offline."];
  return (
    <Stage band={[830, 1090]} full>
    <AbsoluteFill style={{ alignItems: "center", justifyContent: "center" }}>
      {words.map((word, i) => {
        const at = beat(i);
        const p = spring({ frame: frame - at, fps: 60, config: { damping: 9, stiffness: 240, mass: 0.5 } });
        const out = i < 3 ? ease(frame, [beat(i + 1) - 3, beat(i + 1) + 3], [0, 1]) : 0;
        return (
          <div
            key={word}
            style={{
              position: "absolute",
              fontFamily: SANS,
              fontWeight: 700,
              fontSize: 170,
              letterSpacing: -6,
              color: C.white,
              transform: `scale(${(0.5 + 0.5 * p) * (1 + out * 0.5)})`,
              opacity: frame >= at ? (1 - out) : 0,
              filter: out ? `blur(${out * 10}px)` : undefined,
            }}
          >
            {word}
          </div>
        );
      })}
    </AbsoluteFill>
    </Stage>
  );
};

// ─── Bars 37–39: the name on the last chord, the address, and what played the music ───────────

export const Outro: React.FC<{ playedAt?: number }> = ({ playedAt = BAR }) => {
  const frame = useCurrentFrame();
  const enter = spring({ frame, fps: 60, config: { damping: 10, stiffness: 130, mass: 0.7 } });
  const name = spring({ frame, fps: 60, config: { damping: 13, stiffness: 150, mass: 0.7 } });
  const url = spring({ frame: frame - beat(1), fps: 60, config: { damping: 13, stiffness: 150, mass: 0.7 } });
  const played = spring({ frame: frame - playedAt, fps: 60, config: { damping: 13, stiffness: 150, mass: 0.7 } });
  return (
    <Stage band={[470, 1510]} full>
      <Img
        src={staticFile("icons/app_icon.png")}
        style={{
          position: "absolute",
          left: 540,
          top: 720,
          width: 340,
          height: 340,
          transform: `translate(-50%, -50%) scale(${enter})`,
        }}
      />
      <div style={{ position: "absolute", top: 950, left: 0, right: 0, textAlign: "center", fontFamily: SANS, fontWeight: 700, fontSize: 150, letterSpacing: -5, color: C.white, opacity: name, transform: `translateY(${(1 - name) * 50}px)` }}>
        Campfire
      </div>
      <div style={{ position: "absolute", top: 1150, left: 0, right: 0, textAlign: "center", fontFamily: SANS, fontWeight: 700, fontSize: 56, color: C.white, transform: `scale(${url})` }}>
        campfire-songbook.com
      </div>
      <div style={{ position: "absolute", top: 1310, left: 0, right: 0, textAlign: "center", fontFamily: SANS, fontWeight: 400, fontSize: 46, lineHeight: 1.3, color: C.softWhite, opacity: played, transform: `translateY(${(1 - played) * 30}px)` }}>
        Every note you just heard
        <br />
        was played by Campfire.
      </div>
    </Stage>
  );
};
