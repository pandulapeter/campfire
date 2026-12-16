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
import { Easing, useCurrentFrame } from "remotion";
import { C, ease, Icon, MONO, pulse, SANS } from "./kit";

/** The song as the page prints it: the words `PastedChordSheet.kt` gives the app, chords on lines of their own. */
const PAGE: [string, boolean][] = [
  ["[Verse 1]", false],
  ["Am", true],
  ["I am a poor wayfaring stranger", false],
  ["           Dm             Am", true],
  ["Traveling through this world below", false],
  ["Am", true],
  ["There is no sickness, no toil, nor danger", false],
  ["        Dm              Am", true],
  ["In that bright land to which I go", false],
  ["", false],
  ["[Chorus]", false],
  ["      F                 C", true],
  ["I'm going there to see my father", false],
];

const bar = (width: string, height: number, color: string, style?: React.CSSProperties) => (
  <div style={{ width, height, borderRadius: 8, background: color, ...style }} />
);

/**
 * A made-up chord site in a made-up browser, filling a phone's screen: its song between advertisements and under a cookie
 * notice, and its share button pressed just before [sharedAt]. No real site, browser, or share sheet is drawn.
 */
export const WebPage: React.FC<{ sharedAt: number }> = ({ sharedAt }) => {
  const frame = useCurrentFrame();
  const press = sharedAt - 16;
  const tap = pulse(frame, press, 26);
  const scroll = ease(frame, [40, 120], [0, 1], Easing.inOut(Easing.cubic));
  return (
    <div style={{ position: "absolute", inset: 0, background: "#FFFFFF", fontFamily: SANS, color: "#1F1F24", display: "flex", flexDirection: "column" }}>
      <div style={{ height: 118, flexShrink: 0, background: "#F1F1F4", display: "flex", alignItems: "flex-end", padding: "0 18px 14px", gap: 14 }}>
        <div style={{ flex: 1, height: 46, borderRadius: 23, background: "#FFFFFF", display: "flex", alignItems: "center", justifyContent: "center", fontSize: 19, color: "#5B5B66" }}>
          some-chord-site.example
        </div>
      </div>
      <div style={{ flex: 1, overflow: "hidden", position: "relative" }}>
        <div style={{ padding: 20, translate: `0 ${-150 * scroll}px` }}>
          <div style={{ height: 130, borderRadius: 10, background: "#FFE08A", display: "flex", alignItems: "center", justifyContent: "center", fontSize: 30, fontWeight: 700, color: "#7A5B00" }}>ADVERTISEMENT</div>
          <div style={{ marginTop: 24, fontSize: 32, fontWeight: 700, letterSpacing: -1 }}>Wayfaring Stranger Chords</div>
          <div style={{ marginTop: 6, fontSize: 20, color: "#77777F" }}>Traditional</div>
          <div style={{ display: "flex", gap: 10, margin: "16px 0 18px" }}>
            {bar("120px", 30, "#E5E5EB")}
            {bar("90px", 30, "#E5E5EB")}
            {bar("140px", 30, "#E5E5EB")}
          </div>
          <div style={{ fontFamily: MONO, fontSize: 19, lineHeight: "30px", whiteSpace: "pre" }}>
            {PAGE.map(([line, isChords], i) => (
              <div key={i} style={{ height: 30, color: isChords ? "#1565C0" : "#1F1F24", fontWeight: isChords ? 700 : 400 }}>
                {line}
              </div>
            ))}
          </div>
          <div style={{ marginTop: 20, height: 170, borderRadius: 10, background: "#CFE3FF", display: "flex", alignItems: "center", justifyContent: "center", fontSize: 30, fontWeight: 700, color: "#2A4F85" }}>ADVERTISEMENT</div>
          {bar("90%", 20, "#E5E5EB", { marginTop: 24 })}
          {bar("75%", 20, "#E5E5EB", { marginTop: 14 })}
        </div>
        <div style={{ position: "absolute", left: 0, right: 0, bottom: 0, background: "#2B2B33", color: "#FFFFFF", padding: "22px 24px", display: "flex", alignItems: "center", gap: 18, fontSize: 20 }}>
          <span style={{ flex: 1 }}>We value your privacy. Accept 847 partners?</span>
          <span style={{ background: "#4C8BF5", borderRadius: 8, padding: "10px 18px", fontWeight: 500 }}>OK</span>
        </div>
      </div>
      <div style={{ height: 96, flexShrink: 0, background: "#F1F1F4", display: "flex", alignItems: "center", justifyContent: "space-around", position: "relative" }}>
        <Icon name="ic_back" size={34} color="#5B5B66" />
        <div style={{ position: "relative", width: 64, height: 64, display: "flex", alignItems: "center", justifyContent: "center", borderRadius: 32, background: frame >= press ? `${C.orange}44` : undefined, scale: `${1 + tap * 0.35}` }}>
          <Icon name="ic_share" size={38} color={frame >= press ? C.orange : "#5B5B66"} />
        </div>
        <Icon name="ic_more" size={34} color="#5B5B66" />
      </div>
    </div>
  );
};
