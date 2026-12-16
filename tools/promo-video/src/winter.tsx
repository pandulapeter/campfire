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
import { AbsoluteFill, Easing, Img, interpolate, random, staticFile, useCurrentFrame, useVideoConfig } from "remotion";

// The video's winter: Harald Sohlberg's "Winter Night in the Mountains" (1914, in the public domain) behind everything, its
// star over the devices and then over the type, and fine snow falling before it. The painting is the whole decoration: no
// lights, glows, ornaments, or snow drawn on things, which looked like stock footage beside its brushwork.

/** What the winter has to know of the scenes: frames of the whole video, and rectangles ([x, y, width, height]) of the frame. */
export type Staging = {
  /** The scenes' cuts: each sends a gust through the snow. */
  cuts: number[];
  /** From here on there is no device: the star rises over the type. */
  typeOnly: number;
  /** The last chord, on which the star has risen and is at its brightest. */
  lastChord: number;
  /** Where type stands while there are devices, and once there are none: no flake crosses it. */
  calm: { withDevices: Rect[]; typeOnly: Rect[] };
};
export type Rect = [number, number, number, number];

const clamp = { extrapolateLeft: "clamp", extrapolateRight: "clamp" } as const;
const smooth = (t: number) => {
  const c = Math.min(1, Math.max(0, t));
  return c * c * (3 - 2 * c);
};

export const Backdrop: React.FC<{ staging: Staging }> = ({ staging }) => (
  <AbsoluteFill style={{ background: "#06182F" }}>
    <Painting staging={staging} />
    <Snow staging={staging} />
  </AbsoluteFill>
);

/** The picture's proportions, and where in it the star is. */
const ASPECT = 4480 / 3946;
const STAR = { x: 0.5083, y: 0.2888 };

/** How high in the frame the star stands, in parts of its height: above the devices, then above the type. */
const STAR_HEIGHT = { portrait: [0.283, 0.135], square: [0.22, 0.06], landscape: [0.16, 0.06] } as const;

/** Where the painting lies on [frame], held by its star. */
const usePlacement = (staging: Staging) => {
  const frame = useCurrentFrame();
  const { width, height, durationInFrames } = useVideoConfig();
  const format = height > width ? "portrait" : height === width ? "square" : "landscape";
  const closer = (format === "square" ? 1.16 : 1.05) + 0.2 * (frame / durationInFrames);
  const pictureWidth = Math.max(width, height * ASPECT) * closer;
  const pictureHeight = pictureWidth / ASPECT;
  const rise = interpolate(frame, [staging.typeOnly - 10, staging.lastChord], [0, 1], { ...clamp, easing: Easing.inOut(Easing.cubic) });
  const [from, to] = STAR_HEIGHT[format];
  // Never so far up that the picture ends above the frame's bottom edge.
  const top = Math.max(height - pictureHeight, height * (from + (to - from) * rise) - pictureHeight * STAR.y);
  return { format, pictureWidth, pictureHeight, left: width * 0.5 - pictureWidth * STAR.x, top, star: { x: width * 0.5, y: top + pictureHeight * STAR.y } };
};

/**
 * The camera closes in on the star through the whole video, too slowly to be noticed, and tilts down in the last scenes.
 * The painting is graded darker and quieter than it is, for the app to be the brightest thing, and darker still under type.
 */
const Painting: React.FC<{ staging: Staging }> = ({ staging }) => {
  const frame = useCurrentFrame();
  const { format, pictureWidth, pictureHeight, left, top } = usePlacement(staging);
  const typeOnly = smooth((frame - staging.typeOnly + 10) / 40);
  const chord = smooth((frame - staging.lastChord + 4) / 30);
  const picture = (style: React.CSSProperties) => (
    <Img
      src={staticFile("backdrop/sohlberg-winter_night_in_the_mountains.jpg")}
      style={{ position: "absolute", left: 0, top: 0, width: pictureWidth, height: pictureHeight, maxWidth: "none", transform: `translate(${left}px, ${top}px)`, ...style }}
    />
  );
  const aroundStar = `radial-gradient(circle ${pictureWidth * 0.013}px at ${STAR.x * 100}% ${STAR.y * 100}%, black 60%, transparent)`;
  return (
    <AbsoluteFill>
      {picture({ filter: "hue-rotate(-5deg) brightness(0.74) saturate(0.64)" })}
      {/* The star's own strokes, warm again: the contrast leaves the sky round them darker than it is, so it stays as it was. */}
      {picture({ filter: `grayscale(1) contrast(1.9) sepia(0.65) brightness(${1.5 + 0.4 * chord})`, mixBlendMode: "lighten", maskImage: aroundStar, WebkitMaskImage: aroundStar })}
      {format === "landscape" && <AbsoluteFill style={{ opacity: 1 - typeOnly, background: "linear-gradient(90deg, rgba(4,12,28,0.48), rgba(4,12,28,0.36) 32%, rgba(4,12,28,0) 58%)" }} />}
      <AbsoluteFill style={{ opacity: typeOnly, background: "radial-gradient(ellipse 760px 900px at 50% 54%, rgba(4,12,28,0.42) 30%, rgba(4,12,28,0))" }} />
    </AbsoluteFill>
  );
};

/** How far the gusts have blown by [frame], one for each cut behind it. */
const gustsBy = (frame: number, cuts: number[]) =>
  cuts.reduce((sum, cut) => sum + interpolate(frame, [cut - 8, cut + 44], [0, 1], { ...clamp, easing: Easing.bezier(0.3, 0.3, 0.15, 1) }), 0);

/** How much of a flake at ([x], [y]) is seen: nothing inside a rectangle, all of it 70 px away from every one. */
const clearOf = (zones: Rect[], x: number, y: number) =>
  zones.reduce((seen, [left, top, width, height]) => {
    const dx = Math.max(left - x, 0, x - left - width);
    const dy = Math.max(top - y, 0, y - top - height);
    return Math.min(seen, smooth(Math.hypot(dx, dy) / 70));
  }, 1);

type Layer = { name: string; perMegapixel: number; radius: [number, number]; opacity: [number, number]; fall: [number, number]; sway: number; gust: number };

// Fine and sharp, as snow is far from a lens, and blown aslant, so that it is never taken for the painting's stars.
const LAYERS: Layer[] = [
  { name: "far", perMegapixel: 80, radius: [0.8, 1.5], opacity: [0.25, 0.55], fall: [0.7, 1.1], sway: 4, gust: 18 },
  { name: "middle", perMegapixel: 30, radius: [1.6, 3], opacity: [0.5, 0.9], fall: [1.6, 2.5], sway: 10, gust: 60 },
];

const Snow: React.FC<{ staging: Staging }> = ({ staging }) => {
  const frame = useCurrentFrame();
  const { width, height } = useVideoConfig();
  const gusts = gustsBy(frame, staging.cuts);
  const typeOnly = smooth((frame - staging.typeOnly) / 20);
  const { star } = usePlacement(staging);
  const seen = (x: number, y: number) =>
    clearOf([[star.x - 30, star.y - 30, 60, 60]], x, y) * (clearOf(staging.calm.withDevices, x, y) * (1 - typeOnly) + clearOf(staging.calm.typeOnly, x, y) * typeOnly);
  return (
    <AbsoluteFill>
      <svg width={width} height={height}>
        {LAYERS.flatMap(({ name, perMegapixel, radius, opacity, fall, sway, gust }) =>
          Array.from({ length: Math.round((width * height * perMegapixel) / 1e6) }, (_, i) => {
            const r = (key: string) => random(`${name}-${key}-${i}`);
            const pick = ([from, to]: [number, number], key: string) => from + (to - from) * r(key);
            const speed = pick(fall, "fall");
            const margin = 60;
            const wrap = (value: number, length: number) => (((value % length) + length) % length) - margin;
            const y = wrap(r("y") * height + frame * speed, height + margin * 2);
            // The wind blows from the right, the way the devices come in.
            const x = wrap(r("x") * width - frame * speed * 0.42 - gusts * gust, width + margin * 2) + Math.sin(frame / (28 + r("rate") * 14) + r("phase") * 6.28) * sway;
            const level = pick(opacity, "opacity") * seen(x, y);
            if (level < 0.01) return null;
            return <circle key={`${name}-${i}`} cx={x} cy={y} r={pick(radius, "radius")} fill="#F2F6FF" opacity={level} />;
          }),
        )}
      </svg>
    </AbsoluteFill>
  );
};
