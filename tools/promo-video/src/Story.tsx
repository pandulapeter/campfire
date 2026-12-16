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
import { AbsoluteFill, Img, staticFile } from "remotion";
import { C, fontFaces, SANS } from "./kit";
import { Backdrop, Staging } from "./winter";

/** The video's opening view, its star over the icon: nothing is cut, and nothing rises, in a picture. */
const STAGING: Staging = { cuts: [], typeOnly: 1000, lastChord: 1000, calm: { withDevices: [[160, 640, 760, 540]], typeOnly: [] } };

/**
 * A picture for a story on Facebook or Instagram: the icon and the name under the star. The lower third is left to the
 * links added over it there, and nothing stands in the top and bottom strips the apps draw their own controls on.
 */
export const Story: React.FC = () => (
  <AbsoluteFill style={{ background: C.bg }}>
    <style>{fontFaces}</style>
    <Backdrop staging={STAGING} />
    <Img src={staticFile("icons/app_icon.png")} style={{ position: "absolute", left: 375, top: 655, width: 330, height: 330 }} />
    <div style={{ position: "absolute", left: 0, right: 0, top: 1005, textAlign: "center", fontFamily: SANS, fontWeight: 700, fontSize: 168, lineHeight: 1, letterSpacing: -5.6, color: C.white }}>Campfire</div>
  </AbsoluteFill>
);
