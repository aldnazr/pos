---
name: "TillCraft Minimalist — Design System"
description: "Monochrome minimalist design system with crisp hairline dividers, quiet neutral surfaces, and semantic status dots for the TillCraft handheld POS."
---

## Overview

TillCraft Minimalist is a calm, distraction-free Point of Sale (POS) design system built for fast handheld retail operations. It strips away heavy elevation, ornamental badges, and loud color blocks in favor of a pure white canvas, whisper-quiet neutral fills, ultra-fine hairline dividers, and crisp typographic hierarchy. Deep charcoal ink (`#111111`) anchors primary actions and active states, while semantic hues appear strictly as small status dots and stock labels.

## Colors

The palette is intentionally restrained: pure white (`#FFFFFF`) for the primary canvas, soft stone (`#F4F4F5`) for borderless inputs and secondary controls, and deep charcoal ink (`#111111`) for primary actions and active indicators. Semantic colors (`success`, `warning`, `error`) are reserved exclusively for inventory stock health and validation feedback.

```yaml
colors:
  success: "#15803D"
  on-success: "#FFFFFF"
  success-container: "#DCFCE7"
  on-success-container: "#14532D"
  warning: "#B45309"
  on-warning: "#FFFFFF"
  warning-container: "#FEF3C7"
  on-warning-container: "#78350F"
  light:
    primary: "#111111"
    on-primary: "#FFFFFF"
    primary-container: "#27272A"
    on-primary-container: "#FFFFFF"
    secondary: "#52525B"
    on-secondary: "#FFFFFF"
    secondary-container: "#F4F4F5"
    on-secondary-container: "#111111"
    error: "#B91C1C"
    on-error: "#FFFFFF"
    error-container: "#FEE2E2"
    on-error-container: "#991B1B"
    background: "#FFFFFF"
    on-background: "#111111"
    surface: "#FFFFFF"
    surface-container-lowest: "#FFFFFF"
    surface-container-low: "#FAFAFA"
    surface-container: "#F4F4F5"
    surface-container-high: "#E4E4E7"
    on-surface: "#111111"
    on-surface-variant: "#66666B"
    outline: "#71717A"
    outline-variant: "#E4E4E7"
    inverse-surface: "#111111"
    inverse-on-surface: "#FFFFFF"
  dark:
    primary: "#FAFAFA"
    on-primary: "#111111"
    primary-container: "#27272A"
    on-primary-container: "#FAFAFA"
    secondary: "#A1A1AA"
    on-secondary: "#111111"
    secondary-container: "#27272A"
    on-secondary-container: "#FAFAFA"
    error: "#FCA5A5"
    on-error: "#7F1D1D"
    error-container: "#7F1D1D"
    on-error-container: "#FEE2E2"
    background: "#111113"
    on-background: "#FAFAFA"
    surface: "#111113"
    surface-container-lowest: "#18181B"
    surface-container-low: "#1F1F23"
    surface-container: "#27272A"
    surface-container-high: "#3F3F46"
    on-surface: "#FAFAFA"
    on-surface-variant: "#A1A1AA"
    outline: "#71717A"
    outline-variant: "#27272A"
    inverse-surface: "#FAFAFA"
    inverse-on-surface: "#111111"
```

## Typography

**Inter** provides neutral, high-legibility clarity across headings, navigation labels, and product titles. **JetBrains Mono** renders SKU codes, unit prices, and stock counts with crisp `tabular-nums` alignment so figures scan cleanly down a vertical list. Icons use clean `1.6px`-stroke inline SVGs rather than heavy filled icon fonts.

```yaml
typography:
  display-lg:
    fontFamily: "Inter"
    fontSize: 36px
    fontWeight: 600
    lineHeight: 42px
    letterSpacing: -0.5px
  display-lg-mobile:
    fontFamily: "Inter"
    fontSize: 28px
    fontWeight: 600
    lineHeight: 34px
    letterSpacing: -0.25px
  headline-lg:
    fontFamily: "Inter"
    fontSize: 24px
    fontWeight: 600
    lineHeight: 30px
    letterSpacing: -0.25px
  headline-md:
    fontFamily: "Inter"
    fontSize: 18px
    fontWeight: 600
    lineHeight: 24px
    letterSpacing: -0.15px
  title-lg:
    fontFamily: "Inter"
    fontSize: 16px
    fontWeight: 600
    lineHeight: 22px
    letterSpacing: 0px
  title-md:
    fontFamily: "Inter"
    fontSize: 14px
    fontWeight: 500
    lineHeight: 20px
    letterSpacing: 0px
  body-lg:
    fontFamily: "Inter"
    fontSize: 16px
    fontWeight: 400
    lineHeight: 24px
    letterSpacing: 0px
  body-md:
    fontFamily: "Inter"
    fontSize: 14px
    fontWeight: 400
    lineHeight: 20px
    letterSpacing: 0px
  body-sm:
    fontFamily: "Inter"
    fontSize: 12px
    fontWeight: 400
    lineHeight: 16px
    letterSpacing: 0px
  label-lg:
    fontFamily: "Inter"
    fontSize: 14px
    fontWeight: 500
    lineHeight: 20px
    letterSpacing: 0px
  label-md:
    fontFamily: "Inter"
    fontSize: 12px
    fontWeight: 500
    lineHeight: 16px
    letterSpacing: 0px
  mono-md:
    fontFamily: "JetBrains Mono"
    fontSize: 14px
    fontWeight: 500
    lineHeight: 20px
    letterSpacing: 0px
  mono-sm:
    fontFamily: "JetBrains Mono"
    fontSize: 12px
    fontWeight: 400
    lineHeight: 16px
    letterSpacing: 0px
```

## Layout & Spacing

Designed mobile-first for a `390px` handheld terminal using a single-column layout with `20px` horizontal page margins and a strict `4px` / `8px` spacing grid. Lists rely on `1px` horizontal hairline dividers (`divide-y`) and generous vertical row padding rather than boxed cards, keeping the viewport airy and scannable.

```yaml
spacing:
  gutter-xs: 4px
  gutter-sm: 8px
  gutter-md: 12px
  gutter-lg: 16px
  gutter-xl: 24px
  section: 32px
  page-margin: 20px
```

## Elevation & Depth

TillCraft Minimalist is **completely flat**. Hierarchy is communicated through negative space, font weight contrast, and `1px` `outline-variant` hairline dividers—never drop shadows or thick borders. Temporary bottom sheets use a soft `25%` ink backdrop scrim and a crisp top hairline border to separate from the underlying list.

## Shapes

Soft, understated corners keep controls approachable without feeling bubbly: `8px` (`DEFAULT` / `md`) on buttons, search fields, and product thumbnails; `12px` (`lg`) on modal containers; `16px` (`xl`) on bottom sheets; and `9999px` (`full`) reserved exclusively for tiny status indicator dots and toast pills.

```yaml
rounded:
  sm: 4px
  DEFAULT: 8px
  md: 8px
  lg: 12px
  xl: 16px
  full: 9999px
```

## Motion & Micro-interaction

Transitions are subtle and instantaneous: `100ms` color and opacity shifts on hover or tap, and `220ms` smooth vertical entry for bottom sheets. Avoid bounce, scale exaggeration, or decorative looping animations, and honor `prefers-reduced-motion`.

```yaml
motion:
  state-change:
    duration: 100ms
    delay: 0ms
    timingFunction: ease-out
  surface-enter:
    duration: 220ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
  surface-exit:
    duration: 150ms
    delay: 0ms
    timingFunction: cubic-bezier(0.3, 0, 1, 1)
```

## Voice & Content Strategy

Copy is **concise, neutral, and sentence-case**. Avoid exclamation marks, promotional fluff, or redundant helper text. Use clear, short labels (`Catalog`, `New`, `Save`, `Reset filters`) and compact stock indicators (`24 left`, `3 low`, `Out`).

## Components

Component implementations live as individual HTML sticker sheet files in
`components/`. Each file contains the canonical, styled HTML components with
`<!-- COMPONENT: name -->` comment markers. Read each file before use.

- **Badge** → `@components/badge.html` — `badge-numeric`, `badge-dot`
- **Button** → `@components/button.html` — `button-primary`, `button-icon`, `button-with-icon`
- **Card** → `@components/card.html` — `card-elevated`, `card-action`, `card-interactive`, `card-interactive-2`
- **Searchbar** → `@components/searchbar.html` — `searchbar-standard`, `searchbar-with-suggestions`
- **Tabs** → `@components/tabs.html` — `tabs-horizontal`, `tabs-with-icon`
- **Typography** → `@components/typography.html` — `typography-display`, `typography-body`, `typography-label`
