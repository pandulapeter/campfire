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
import { useCurrentFrame } from "remotion";
import { C, Icon, MONO, pulse, SANS, SHADOW } from "./kit";

/** The song as the page prints it: the words `PastedChordSheet.kt` gives the app, chords on lines of their own. */
const PAGE: [string, boolean][] = [
  ["[Verse 1]", false],
  ["C", true],
  ["Deck the halls with boughs of holly", false],
  ["G        C       G     C", true],
  ["Fa la la la la, la la la la", false],
  ["C", true],
  ["'Tis the season to be jolly", false],
  ["G        C       G     C", true],
  ["Fa la la la la, la la la la", false],
  ["", false],
  ["[Verse 2]", false],
  ["G                C", true],
  ["Don we now our gay apparel", false],
];

/** The window's size, and where in it the song stands: what lifts off the page starts there. */
export const PAGE_WIDTH = 980;
const PAGE_HEIGHT = 1080;
export const SONG = { x: 24, y: 268, width: 640, height: 624 };

/** The song alone, as it stands on the page. */
export const SongSheet: React.FC = () => (
  <div style={{ width: SONG.width, height: SONG.height, boxSizing: "border-box", padding: "18px 20px", background: "#FFFFFF", color: "#1F1F24" }}>
    <div style={{ fontFamily: SANS, fontSize: 42, fontWeight: 700, letterSpacing: -1.4, lineHeight: "50px" }}>Deck the Halls Chords</div>
    <div style={{ fontFamily: SANS, fontSize: 25, color: "#77777F", lineHeight: "40px", marginBottom: 12 }}>Traditional</div>
    <div style={{ fontFamily: MONO, fontSize: 27, lineHeight: "37px", whiteSpace: "pre" }}>
      {PAGE.map(([line, isChords], i) => (
        <div key={i} style={{ height: 37, color: isChords ? "#1565C0" : "#1F1F24", fontWeight: isChords ? 700 : 400 }}>
          {line}
        </div>
      ))}
    </div>
  </div>
);

const Ad: React.FC<{ x: number; y: number; width: number; height: number; background: string; color: string; children: React.ReactNode }> = ({ x, y, width, height, background, color, children }) => (
  <div style={{ position: "absolute", left: x, top: y, width, height, borderRadius: 10, background, color, display: "flex", flexDirection: "column", alignItems: "center", justifyContent: "center", textAlign: "center", lineHeight: 1.15, fontWeight: 700, fontSize: 38 }}>
    {children}
    <span style={{ position: "absolute", right: 10, top: 7, fontSize: 17, fontWeight: 500, opacity: 0.7 }}>Ad</span>
  </div>
);

/**
 * A made-up chord site in a made-up browser's window: its song between advertisements and over a cookie notice, and the
 * window's share button pressed just before [sharedAt]. No real site, browser, or advertiser is drawn.
 */
export const WebPage: React.FC<{ sharedAt: number }> = ({ sharedAt }) => {
  const frame = useCurrentFrame();
  const press = sharedAt - 16;
  const tap = pulse(frame, press, 26);
  // The advertisements blink on the half bar, as they do.
  const blink = Math.floor(frame / 45) % 2 === 0;
  return (
    <div style={{ position: "relative", width: PAGE_WIDTH, height: PAGE_HEIGHT, fontFamily: SANS }}>
      <div style={{ position: "absolute", inset: 0, borderRadius: 26, overflow: "hidden", background: "#FFFFFF" }}>
        <div style={{ position: "absolute", left: 0, right: 0, top: 0, height: 92, background: "#E9E9EE", display: "flex", alignItems: "center", gap: 22, padding: "0 28px" }}>
          <div style={{ display: "flex", gap: 12 }}>
            {["#FF6159", "#FFBD2E", "#28C941"].map((color) => (
              <span key={color} style={{ width: 22, height: 22, borderRadius: 11, background: color }} />
            ))}
          </div>
          <div style={{ flex: 1, height: 54, borderRadius: 27, background: "#FFFFFF", display: "flex", alignItems: "center", justifyContent: "center", fontSize: 26, color: "#5B5B66" }}>some-chord-site.example</div>
          <div style={{ width: 64, height: 64, display: "flex", alignItems: "center", justifyContent: "center", borderRadius: 32, background: frame >= press ? C.orange : undefined, scale: `${1 + tap * 0.35}` }}>
            <Icon name="ic_share" size={38} color={frame >= press ? "#4A2E00" : "#5B5B66"} />
          </div>
        </div>
        <Ad x={24} y={114} width={932} height={132} background={blink ? "#FFE08A" : "#FFD14D"} color="#7A5B00">
          MEGA SALE! CLICK NOW!
        </Ad>
        <Ad x={688} y={268} width={268} height={330} background={blink ? "#CFE3FF" : "#B4D2FF"} color="#2A4F85">
          <span>You won</span>
          <span>a prize!</span>
          <span style={{ marginTop: 26, padding: "12px 28px", borderRadius: 10, background: "#2A4F85", color: "#FFFFFF", fontSize: 30 }}>CLAIM</span>
        </Ad>
        <Ad x={688} y={620} width={268} height={272} background={blink ? "#FFD3E6" : "#FFBBD8"} color="#8A2257">
          <span>Learn guitar</span>
          <span>in 5 minutes</span>
        </Ad>
        <div style={{ position: "absolute", left: SONG.x, top: SONG.y }}>
          <SongSheet />
        </div>
        <div style={{ position: "absolute", left: 0, right: 0, bottom: 0, height: 164, boxSizing: "border-box", background: "#2B2B33", color: "#FFFFFF", padding: "0 36px", display: "flex", alignItems: "center", gap: 24, fontSize: 32, lineHeight: 1.25 }}>
          <span style={{ flex: 1 }}>
            We value your privacy.
            <br />
            Accept 847 partners?
          </span>
          <span style={{ background: "#4C8BF5", borderRadius: 12, padding: "18px 34px", fontWeight: 500 }}>Accept all</span>
        </div>
      </div>
      <div style={{ position: "absolute", inset: 0, borderRadius: 26, border: "3px solid #BDB8AA", boxShadow: SHADOW }} />
    </div>
  );
};
