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
import { AbsoluteFill, Easing, Freeze, Img, Sequence, spring, staticFile, useCurrentFrame, useVideoConfig } from "remotion";
import {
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
import { Backdrop, Rect, Staging } from "./winter";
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

/** Where the headlines and the name stand in each format, and the column of the scenes that are all type. */
const CALM: Record<ReturnType<typeof useFormat>, Staging["calm"]> = {
  portrait: { withDevices: [[130, 190, 820, 260], [60, 1760, 960, 60]], typeOnly: [[190, 480, 700, 960]] },
  square: { withDevices: [[190, 60, 700, 170], [240, 1000, 610, 50]], typeOnly: [[270, 90, 540, 900]] },
  landscape: { withDevices: [[100, 400, 740, 280], [1030, 1010, 830, 60]], typeOnly: [[640, 80, 640, 920]] },
};

const staging = (calm: { withDevices: Rect[]; typeOnly: Rect[] }): Staging => ({
  cuts: [S.import, S.transpose, S.toolbox, S.everywhere, S.promises].map(({ from }) => from),
  typeOnly: S.promises.from,
  lastChord: S.outro.from + BAR,
  calm,
});

export const Promo: React.FC = () => (
  <AbsoluteFill style={{ background: C.bg }}>
    <style>{fontFaces}</style>
    <Backdrop staging={staging(CALM[useFormat()])} />
    {scene(S.groovebox, <Groovebox />, "hold")}
    {scene(S.play, <Play />)}
    {scene(S.import, <Import />)}
    {scene(S.transpose, <Transpose />)}
    {scene(S.toolbox, <Toolbox />, "hold")}
    {scene(S.setlist, <Setlist />)}
    {scene(S.everywhere, <Everywhere />)}
    {scene(S.promises, <Promises />, "cut")}
    {scene(S.outro, <Outro />, "cut")}
  </AbsoluteFill>
);

/** How far into the next scene a scene runs on, under the next scene's devices coming in. */
const OVERLAP = 16;

/**
 * How a scene ends: it sinks out of the frame as the next one's devices blow in with the snow's gust, never fading, so that
 * two screens are not seen through each other; it holds still where the next scene's phone stands exactly where its own
 * does, and only the screen changes; or it is cut.
 */
type Ending = "sink" | "hold" | "cut";

const scene = (s: { from: number; bars: number }, content: React.ReactNode, ending: Ending = "sink") => (
  <Sequence from={s.from} durationInFrames={Math.round(s.bars * BAR) + (ending === "cut" ? 0 : OVERLAP)}>
    <Exit duration={Math.round(s.bars * BAR)} enabled={ending === "sink"}>
      {content}
    </Exit>
  </Sequence>
);

const Exit: React.FC<{ duration: number; enabled: boolean; children: React.ReactNode }> = ({ duration, enabled, children }) => {
  const frame = useCurrentFrame();
  const { height } = useVideoConfig();
  const t = enabled ? ease(frame, [duration - 10, duration + OVERLAP - 2], [0, 1], Easing.in(Easing.cubic)) : 0;
  return <AbsoluteFill style={{ transform: `translateY(${t * height * 1.1}px)` }}>{children}</AbsoluteFill>;
};

type Enter = "bottom" | "right" | "dissolve";

/** How long a screen takes to change into the next one in the same phone. */
const DISSOLVE = 12;

/**
 * Places a device centred on (x, y), gliding in at [at] from the side [enter] names without overshooting, or dissolving in
 * over the one standing in its place. An [at] below zero has the device already on its way when the scene starts.
 */
const Place: React.FC<{ x?: number; y: number; at: number; from?: number; enter?: Enter; children: React.ReactNode }> = ({
  x = 540,
  y,
  at,
  from = 1300,
  enter = "right",
  children,
}) => {
  const frame = useCurrentFrame();
  const away = enter === "dissolve" ? 0 : (1 - arrival(frame, at)) * from;
  return (
    <div
      style={{
        position: "absolute",
        left: x,
        top: y,
        transform: `translate(-50%, -50%) ${enter === "bottom" ? `translateY(${away}px)` : `translateX(${away}px) rotate(${away * 0.004}deg)`}`,
        opacity: enter === "dissolve" ? ease(frame, [0, DISSOLVE], [0, 1], Easing.inOut(Easing.quad)) : away < from ? 1 : 0,
      }}
    >
      {children}
    </div>
  );
};

/** The glide of everything that comes in: most of the way within half a beat, and a long settling. */
const arrival = (frame: number, at: number) => ease(frame, [at, at + 40], [0, 1], Easing.bezier(0.16, 1, 0.3, 1));

/** The top of a phone [height] tall, outlines included, that [Place] centres on [y]. */
const phoneTop = (y: number, height = 1180) => y - (height * 1.036) / 2;

/** The top of a tablet or laptop [width] wide that [Place] centres on [y], its laptop base included. */
const slateTop = (y: number, width: number, aspect: number, laptop = false) =>
  y - (width / aspect + width * (laptop ? 0.044 + 0.035 : 0.06)) / 2;

/**
 * A phone drawn close up, its top where [Place] puts a whole one's and its lower part running off the frame: for a scene
 * whose clip shows everything it has to in the screen's upper two thirds.
 */
const CloseUp: React.FC<{ y?: number; scale?: number; enter?: Enter; children: React.ReactNode }> = ({ y = 1215, scale = 1.36, enter, children }) => (
  <div style={{ position: "absolute", inset: 0, transform: `scale(${scale})`, transformOrigin: `540px ${phoneTop(y)}px` }}>
    <Place y={y} at={-8} enter={enter}>
      <Phone height={1180}>{children}</Phone>
    </Place>
  </div>
);

/** A chip's spring takes about five frames to be mostly there, so a chip meant to land on [frame] starts that early. */
const landing = (frame: number) => frame - 5;

/** How long before its scene's end a headline leaves. */
const HEADLINE_EXIT = 14;

// ─── Bars 1–4: the soundtrack's own style, a track unmuted a bar as the music brings it in ───

// What the clip unmutes one after another, a bar each (`PROMO_ENTRANCES` in Promo.kt): text, icon, x, y.
const TRACKS: [string, string, number, number][] = [
  ["Drums", "ic_metronome_body", 168, 1745],
  ["Bass", "ic_sound", 382, 1745],
  ["Guitar", "ic_tuner", 591, 1745],
  ["Keys & bells", "ic_piano", 864, 1745],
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
        {TRACKS.map(([text, icon, x, y], i) => (
          <Chip key={text} at={landing(i * BAR)} x={x} y={y} color={i % 2 ? C.purple : C.orange} icon={icon} text={text} size={36} exitAt={S.groovebox.bars * BAR - HEADLINE_EXIT} />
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
        <CloseUp enter="dissolve">
          <Clip name="play" />
        </CloseUp>
        <Chip at={landing(BAR)} x={330} y={1690} color={C.orange} icon="ic_chords" text="Follows your chords" size={44} />
        <Chip at={landing(2 * BAR)} x={745} y={1800} color={C.purple} icon="ic_backing" text="22 built-in styles" size={44} />
      </Stage>
      <Headline band={[590, 1830]} deviceTop={604} at={0} step={BEAT} lines={["A songbook", "that plays along."]} size={96} exitAt={NAME_AT - HEADLINE_EXIT} />
      <Name at={NAME_AT} exitAt={S.play.bars * BAR - HEADLINE_EXIT} format={format} />
    </AbsoluteFill>
  );
};

/** The icon and the name where the headline was. */
const Name: React.FC<{ at: number; exitAt: number; format: ReturnType<typeof useFormat> }> = ({ at, exitAt, format }) => {
  const frame = useCurrentFrame();
  const icon = spring({ frame: frame - at + 4, fps: 60, config: { damping: 19, stiffness: 150, mass: 0.7 } });
  const name = spring({ frame: frame - at, fps: 60, config: { damping: 20, stiffness: 130, mass: 0.7 } });
  const exit = ease(frame, [exitAt, exitAt + 14], [0, 1], Easing.in(Easing.cubic));
  const place: React.CSSProperties = {
    portrait: { left: 0, width: 1080, top: 320, scale: "1" },
    square: { left: 0, width: 1080, top: 145, scale: "0.8" },
    landscape: { left: 0, width: 1000, top: 540, scale: "1" },
  }[format];
  return (
    <div style={{ position: "absolute", display: "flex", justifyContent: "center", alignItems: "center", gap: 34, height: 0, opacity: 1 - exit, translate: `0 ${-exit * 40}px`, ...place }}>
      <div style={{ opacity: icon, transform: `scale(${0.8 + 0.2 * icon})` }}>
        <Img src={staticFile("icons/app_icon.png")} style={{ display: "block", width: 160, height: 160 }} />
      </div>
      <div style={{ fontFamily: SANS, fontWeight: 700, fontSize: 140, letterSpacing: -5, color: C.white }}>
        <span style={{ display: "inline-block", opacity: name, transform: `translateX(${(1 - name) * -36}px)` }}>Campfire</span>
      </div>
    </div>
  );
};

// ─── Bars 8–11: a web page shared, and the song it holds open in the editor ──────────────────

// What else is brought in, beside the phone: text, icon, x, y.
const SOURCES: [string, string, number, number][] = [
  ["PDF & Word", "ic_attachment_document", 205, 1010],
  ["Copied text", "ic_content_paste", 870, 1130],
  ["Other songbook apps", "ic_songs", 285, 1270],
  ["Zip archives", "ic_archive", 855, 1410],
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
  const enter = arrival(frame, -8);
  const back = ease(frame, [SHARED_AT - 2, SHARED_AT + 34], [0, 1], Easing.inOut(Easing.cubic));
  const lift = ease(frame, [SHARED_AT - 12, SHARED_AT + 2], [0, 1], Easing.out(Easing.cubic));
  const fly = ease(frame, [SHARED_AT, LANDED_AT], [0, 1], Easing.inOut(Easing.cubic));
  const gone = ease(frame, [LANDED_AT - 12, LANDED_AT + 16], [0, 1], Easing.inOut(Easing.quad));
  const closer = ease(frame, [LANDED_AT - 12, LANDED_AT + 30], [0, 1], Easing.inOut(Easing.cubic));
  const sources = SHARED_AT + BAR;
  return (
    <AbsoluteFill>
      <Stage band={[590, 1830]}>
        <div style={{ position: "absolute", left: PAGE_LEFT, top: PAGE_TOP, transformOrigin: "50% 0", transform: `translateX(${(1 - enter) * 1300}px) translateY(${-back * 14}px) scale(${1 - back * 0.07 - gone * 0.1})`, opacity: 1 - gone }}>
          <WebPage sharedAt={SHARED_AT} />
        </div>
        <div style={{ position: "absolute", inset: 0, transform: `translateY(${-165 * closer}px) scale(${1.16 + 0.23 * closer})`, transformOrigin: `540px ${phoneTop(1380)}px` }}>
          <Place y={1380} at={SHARED_AT - 4} enter="bottom">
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
              border: `4px solid ${C.orange}`,
              margin: -4,
              transform: `translate(${fly * (540 - PAGE_LEFT - SONG.x - SONG.width / 2)}px, ${-18 * lift + fly * 150}px) rotate(${-3 * lift * (1 - fly)}deg) scale(${1 + 0.05 * lift - fly * 0.2})`,
              opacity: 1 - ease(frame, [LANDED_AT - 8, LANDED_AT + 8], [0, 1], Easing.linear),
            }}
          >
            <SongSheet />
          </div>
        )}
        {SOURCES.map(([text, icon, x, y], i) => (
          <Chip key={text} at={landing(sources + i * BEAT)} x={x} y={y} color={i % 2 ? C.purple : C.orange} icon={icon} text={text} size={44} />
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
  const p = spring({ frame: frame - at + 3, fps: 60, config: { damping: 15, stiffness: 220, mass: 0.5 } });
  return (
    <AbsoluteFill>
      <Stage band={[590, 1830]}>
        <Place y={1215} at={-8}>
          <Phone height={1180}>
            <Clip name="transpose" />
          </Phone>
        </Place>
        <div
          style={{
            position: "absolute",
            left: 820,
            top: 1390,
            transform: `translate(-50%, -50%) scale(${(0.7 + 0.3 * p) * (1 + 0.06 * kick)})`,
            opacity: Math.min(1, p * 2),
            display: "flex",
            alignItems: "baseline",
            gap: 22,
            padding: "18px 44px",
            borderRadius: 999,
            background: C.chip,
            border: `2px solid ${C.chipEdge}`,
            boxShadow: "0 14px 40px rgba(2,8,22,0.45)",
            fontFamily: SANS,
            fontWeight: 500,
            whiteSpace: "nowrap",
          }}
        >
          <span style={{ fontFamily: MONO, fontWeight: 700, fontSize: 120, color: C.orange, letterSpacing: -4 }}>{chord}</span>
          <span style={{ fontSize: 52, color: C.orange }}>{label}</span>
        </div>
      </Stage>
      <Headline band={[590, 1830]} deviceTop={phoneTop(1215)} at={0} step={BEAT} lines={["Change the key.", "The band follows."]} size={84} exitAt={S.transpose.bars * BAR - HEADLINE_EXIT} />
    </AbsoluteFill>
  );
};

// ─── Bar 14: the Chords tab turned from the ukulele to the keyboard, and the tools beside it ──

/** The tools leave with the headline, before the phone's screen changes into the next scene's. */
const TOOLS_EXIT = BAR - HEADLINE_EXIT + 4;

const Toolbox: React.FC = () => (
  <AbsoluteFill>
    <Stage band={[590, 1830]}>
      <CloseUp>
        <Clip name="chords" />
      </CloseUp>
      <Chip at={landing(BEAT)} x={200} y={1540} color={C.orange} icon="ic_tuner" text="Tuner" size={48} exitAt={TOOLS_EXIT} />
      <Chip at={landing(2 * BEAT)} x={810} y={1620} color={C.purple} icon="ic_metronome_body" text="Metronome" size={48} exitAt={TOOLS_EXIT} />
      <Chip at={landing(3 * BEAT)} x={330} y={1740} color={C.orange} icon="ic_scales" text="Scales" size={48} exitAt={TOOLS_EXIT} />
    </Stage>
    <Headline band={[590, 1830]} deviceTop={604} at={0} step={6} lines={["Chord diagrams", "for your instrument."]} size={84} exitAt={BAR - HEADLINE_EXIT} />
  </AbsoluteFill>
);

// ─── Bar 15: the setlist rearranged by a drag, the song dropped on the third beat ─────────────

const Setlist: React.FC = () => (
  <AbsoluteFill>
    <Stage band={[590, 1830]}>
      <CloseUp enter="dissolve">
        <Clip name="setlist-reorder" />
      </CloseUp>
      <Chip at={landing(BEAT)} x={245} y={1600} color={C.orange} icon="ic_attachment_document" text="PDF export" size={46} />
      <Chip at={landing(2 * BEAT)} x={735} y={1730} color={C.purple} icon="ic_link" text="Share links & QR codes" size={46} />
    </Stage>
    <Headline band={[590, 1830]} deviceTop={604} at={0} step={6} lines={["Setlists,", "ready for the party."]} size={84} exitAt={BAR - HEADLINE_EXIT} />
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
      <Place x={540} y={760} at={-8}>
        <Slate width={860} aspect={LAPTOP_ASPECT} laptop light={t > 0.5}>
          <Still name="laptop-song-dark" />
          <CircleReveal from={LIGHT_FROM} to={LIGHT_TO + 6} x={430} y={270} easing={Easing.out(Easing.cubic)}>
            <Still name="laptop-song-light" />
          </CircleReveal>
        </Slate>
      </Place>
      <Place x={414} y={1250} at={landing(BAR) - 6} enter="bottom">
        <Slate width={520} aspect={2064 / 2752} light>
          <Still name="ipad-portrait-song-light" />
        </Slate>
      </Place>
      <Place x={804} y={1270} at={landing(BAR + HALF) - 6} enter="bottom">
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
    <Stage band={[230, 1400]} full>
      {["Free.", "No ads.", "No account.", "Offline."].map((word, i) => {
        const p = spring({ frame: frame - i * BEAT + 2, fps: 60, config: { damping: 18, stiffness: 240, mass: 0.5 } });
        return (
          <div
            key={word}
            style={{ position: "absolute", left: 0, right: 0, top: 560 + i * 200, textAlign: "center", fontFamily: SANS, fontWeight: 700, fontSize: 160, lineHeight: 1.2, letterSpacing: -6, color: C.white, opacity: Math.min(1, p * 1.5), transform: `translateY(${(1 - p) * 36}px)` }}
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
  const format = useFormat();
  const arrive = (at: number, damping = 19) => spring({ frame: frame - at, fps: 60, config: { damping, stiffness: 150, mass: 0.7 } });
  const icon = arrive(0);
  const name = arrive(0);
  const url = arrive(HALF);
  const last = arrive(BAR);
  const line: React.CSSProperties = { position: "absolute", left: 0, right: 0, textAlign: "center", fontFamily: SANS, color: C.white };
  return (
    <AbsoluteFill>
      <Stage band={[270, 1620]} full>
      <div style={{ ...line, top: 425, fontSize: 92, letterSpacing: -4.6, opacity: last, transform: `translateY(${(1 - last) * 40}px)` }}>Merry Christmas!</div>
      <div style={{ position: "absolute", left: 540, top: 800, transform: `translate(-50%, -50%) scale(${0.8 + 0.2 * icon})`, opacity: icon }}>
        <Img src={staticFile("icons/app_icon.png")} style={{ display: "block", width: 300, height: 300 }} />
      </div>
      <div style={{ ...line, top: 965, fontWeight: 700, fontSize: 150, letterSpacing: -5, opacity: name, transform: `translateY(${(1 - name) * 50}px)` }}>Campfire</div>
      <div style={{ ...line, top: 1148, fontWeight: 700, fontSize: 56, opacity: url, transform: `translateY(${(1 - url) * 30}px)` }}>campfire-songbook.com</div>
      <div style={{ ...line, top: 1345, fontSize: 46, lineHeight: 1.3, color: C.softWhite, opacity: last, transform: `translateY(${(1 - last) * 30}px)` }}>
        Every note you just heard
        <br />
        was played by Campfire.
      </div>
      </Stage>
      <div style={{ ...line, bottom: format === "portrait" ? 84 : 34, fontSize: format === "portrait" ? 27 : 22, color: C.credit, opacity: last }}>Painting: Harald Sohlberg, Winter Night in the Mountains, 1914</div>
    </AbsoluteFill>
  );
};
