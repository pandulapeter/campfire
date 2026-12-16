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
import { AbsoluteFill, Img, random, staticFile, useCurrentFrame, useVideoConfig } from "remotion";

// The video's Christmas decorations. Crisp shapes only: a blurred flake or a bulb's glow encodes as blocks.

/** Snow falling behind everything, the same on every render. */
export const Snow: React.FC = () => {
  const frame = useCurrentFrame();
  const { width, height } = useVideoConfig();
  return (
    <AbsoluteFill>
      <svg width={width} height={height}>
        {Array.from({ length: Math.round((width * height) / 21000) }, (_, i) => {
          const near = random(`size-${i}`);
          const radius = 2.5 + near * near * 7;
          const fall = height + 40;
          const y = ((random(`y-${i}`) * fall + frame * (0.9 + near * 2.3)) % fall) - 20;
          const x = random(`x-${i}`) * width + Math.sin(frame / (40 + near * 30) + i) * (8 + near * 18);
          return <circle key={i} cx={x} cy={y} r={radius} fill="#FFFFFF" opacity={0.25 + near * 0.5} />;
        })}
      </svg>
    </AbsoluteFill>
  );
};

const BULBS = ["#FFC94D", "#7ED07F", "#FF8A7A", "#8FC7FF"];

/** A string of lights along the frame's top edge, every other bulb lit, changing over on each of the music's beats. */
export const Lights: React.FC = () => {
  const frame = useCurrentFrame();
  const { width, height } = useVideoConfig();
  const size = height > width ? 1 : 0.62;
  const swags = height > width ? 3 : width > height ? 7 : 4;
  const span = width / swags;
  const sag = 62 * size;
  const beat = Math.floor(frame / 22.5);
  const wire = Array.from({ length: swags }, (_, i) => `M ${i * span} -6 Q ${(i + 0.5) * span} ${sag * 2} ${(i + 1) * span} -6`).join(" ");
  return (
    <AbsoluteFill>
      <svg width={width} height={height}>
        <path d={wire} fill="none" stroke="#17351F" strokeWidth={5 * size} />
        {Array.from({ length: swags * 5 }, (_, i) => {
          const t = ((i % 5) + 0.5) / 5;
          const x = (Math.floor(i / 5) + t) * span;
          const y = -6 * (1 - t) ** 2 + 2 * t * (1 - t) * sag * 2 - 6 * t ** 2;
          const tilt = (0.5 - t) * -38;
          return (
            <g key={i} transform={`translate(${x} ${y}) rotate(${tilt}) scale(${size})`}>
              <rect x={-8} y={-4} width={16} height={15} rx={3} fill="#17351F" />
              <path d="M 0 46 C -20 34 -17 11 0 11 C 17 11 20 34 0 46 Z" fill={BULBS[i % BULBS.length]} opacity={(i + beat) % 2 ? 0.38 : 1} />
            </g>
          );
        })}
      </svg>
    </AbsoluteFill>
  );
};

/**
 * Snow settled on the top edge of a device [width] wide whose corners have [radius], in lumps of uneven size
 * that end within its [bezel], so that none of the app is covered. */
export const SnowCap: React.FC<{ width: number; radius: number; bezel: number }> = ({ width, radius, bezel }) => {
  const depth = Math.min(30, width * 0.042);
  const left = radius * 0.5;
  const right = width - radius * 0.5;
  const lumps = Math.max(5, Math.round((right - left) / (depth * 3.4)));
  const step = (right - left) / lumps;
  // Its underside, from right to left: each lump hangs over the edge by its own amount.
  const under = Array.from({ length: lumps }, (_, i) => {
    const x = right - i * step;
    const hang = bezel * (0.6 + 0.62 * random(`lump-${i}`));
    return `C ${x - step * 0.1} ${hang} ${x - step * 0.9} ${hang} ${x - step} ${i === lumps - 1 ? radius * 0.14 : bezel * 0.15}`;
  }).join(" ");
  return (
    <svg width={width} height={depth * 4} style={{ position: "absolute", left: 0, top: 0, overflow: "visible" }}>
      <path
        d={`M ${left} ${radius * 0.14} C ${left + depth * 0.3} ${-depth * 0.75} ${left + step} ${-depth * 0.8} ${left + step * 1.6} ${-depth * 0.65} S ${width * 0.45} ${-depth * 1.05} ${width * 0.56} ${-depth * 0.7} S ${right - depth * 0.3} ${-depth * 0.75} ${right} ${radius * 0.14} ${under} Z`}
        fill="#FFFFFF"
      />
    </svg>
  );
};

/** The app's green icon, [size] wide, in a Santa hat outlined like a sticker so that its red stands off the backdrop's. */
export const ChristmasIcon: React.FC<{ size: number }> = ({ size }) => (
  <div style={{ position: "relative", width: size, height: size }}>
    <Img src={staticFile("icons/app_icon_green.png")} style={{ width: size, height: size }} />
    <svg viewBox="0 0 200 150" style={{ position: "absolute", width: size * 0.82, left: size * 0.4, top: -size * 0.27, rotate: "17deg", overflow: "visible" }}>
      {["#FFFFFF", undefined].map((outline, i) => (
        <g key={i} stroke={outline} strokeWidth={outline ? 14 : 0} strokeLinejoin="round">
          <path d="M 22 112 C 34 50 78 8 122 14 C 158 20 178 50 184 84 L 160 114 Z" fill={outline ?? "#E8383D"} />
          <rect x={6} y={100} width={170} height={38} rx={19} fill="#FFFFFF" />
          <circle cx={184} cy={94} r={19} fill="#FFFFFF" />
        </g>
      ))}
    </svg>
  </div>
);
