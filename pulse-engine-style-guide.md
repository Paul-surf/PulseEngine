# PULSE ENGINE — Design System Reference
> Use this file as a styling template. All values are copy-paste ready for Tailwind config + CSS.

---

## 1. FOUNDATION

### Color Palette
All colors are registered as Tailwind custom tokens. Use them as class names (e.g. `bg-surface`, `text-primary`).

| Token                     | Hex       | Role / When to use                              |
|---------------------------|-----------|-------------------------------------------------|
| `surface` / `background`  | `#131313` | Page background                                 |
| `surface-dim`             | `#131313` | Sticky headers, darkest layer                   |
| `surface-container-lowest`| `#0e0e0e` | Deepest container (rarely used)                 |
| `surface-container-low`   | `#1c1b1b` | Slightly elevated container (cards, nav bg)     |
| `surface-container`       | `#201f1f` | Default card / list item background             |
| `surface-container-high`  | `#2a2a2a` | Hover states, progress bar backgrounds          |
| `surface-container-highest`| `#353534`| Highest elevation surface                       |
| `surface-bright`          | `#393939` | Bright surface variant                          |
| `surface-variant`         | `#353534` | Icon container backgrounds                      |
| `primary`                 | `#ffffff` | Main text, headings, key UI elements            |
| `on-primary`              | `#2f3131` | Text/icons on top of primary-colored surfaces   |
| `on-surface`              | `#e5e2e1` | Body text on dark backgrounds                   |
| `on-surface-variant`      | `#c4c7c8` | Secondary / muted text, inactive labels         |
| `outline`                 | `#8e9192` | Borders, dividers, de-emphasized text           |
| `outline-variant`         | `#444748` | Subtle borders                                  |
| `secondary-container`     | `#de0541` | **Primary accent** — active states, CTAs, glow  |
| `on-secondary-container`  | `#fff1f1` | Text on red accent surfaces                     |
| `secondary`               | `#ffb3b5` | Soft pink — secondary accent                    |
| `on-tertiary-container`   | `#9436c3` | Purple accent — used for trending/positive icons|
| `inverse-surface`         | `#e5e2e1` | Light surface for inverted contexts             |
| `inverse-on-surface`      | `#313030` | Text on inverse surfaces                        |
| `error-container`         | `#93000a` | Error state backgrounds                         |
| `on-error-container`      | `#ffdad6` | Error state text                                |

**Accent hierarchy:**
- Red (`#de0541`) = primary action, live/active state, pulse glow
- Purple (`#9436c3`) = positive trend, tertiary highlight
- Pink (`#ffb3b5`) = soft secondary accent

---

## 2. TYPOGRAPHY

All fonts use **Inter**. Set via `font-family: 'Inter', sans-serif` on body.
Enable: `font-variation-settings` for smooth rendering + `-webkit-font-smoothing: antialiased`.

| Token               | Size  | Line Height | Weight | Letter Spacing | Use case                      |
|---------------------|-------|-------------|--------|----------------|-------------------------------|
| `display-lg`        | 48px  | 56px        | 800    | -0.02em        | Hero numbers (e.g. BPM)       |
| `display-lg-mobile` | 40px  | 48px        | 800    | —              | Page titles, large headings   |
| `headline-lg`       | 32px  | 40px        | 700    | -0.01em        | Section headings              |
| `headline-md`       | 24px  | 32px        | 700    | —              | Card headings, button labels  |
| `body-lg`           | 18px  | 28px        | 400    | —              | Readable body copy            |
| `body-md`           | 16px  | 24px        | 400    | —              | Default body text             |
| `label-lg`          | 14px  | 20px        | 600    | 0.05em         | Nav labels, section headers   |
| `label-sm`          | 12px  | 16px        | 500    | 0.05em         | Metadata, captions, badges    |

---

## 3. SPACING SCALE

| Token                      | Value | Use case                       |
|----------------------------|-------|--------------------------------|
| `unit`                     | 8px   | Base unit                      |
| `gutter`                   | 16px  | Gap between grid items         |
| `container-padding-mobile` | 16px  | Horizontal page padding        |
| `container-padding-tablet` | 24px  | Horizontal page padding tablet |
| `section-gap`              | 32px  | Vertical spacing between sections |

---

## 4. BORDER RADIUS

| Token     | Value  | Use case                        |
|-----------|--------|---------------------------------|
| `DEFAULT` | 4px    | Small elements, tags            |
| `lg`      | 8px    | Buttons, small cards            |
| `xl`      | 12px   | Cards, containers, modals       |
| `full`    | 9999px | Pills, toggles, status dots     |

---

## 5. REUSABLE COMPONENT PATTERNS

### Glass Card
Semi-transparent elevated surface. Used for stat cards, overlays.
```css
.glass-card {
  background: rgba(30, 30, 30, 0.6);   /* or 0.8 for more opaque */
  backdrop-filter: blur(12px);
  -webkit-backdrop-filter: blur(12px);
  border: 1px solid rgba(255, 255, 255, 0.08);
  border-radius: 12px; /* xl */
}
```

### Pulse Glow (Red Accent Shadow)
Used on CTAs, active icons, connected device indicators.
```css
.pulse-glow {
  box-shadow: 0 0 20px rgba(255, 45, 85, 0.25);
  /* stronger version: */
  box-shadow: 0 0 25px rgba(255, 45, 85, 0.3);
}
```

### Active Nav Item
```css
/* Tailwind classes: */
text-primary bg-secondary-container/20 rounded-xl px-3 py-1
ring-1 ring-white/10 shadow-[0_0_15px_rgba(255,45,85,0.3)]
```

### Inactive Nav Item
```css
/* Tailwind classes: */
text-on-surface-variant opacity-60 hover:bg-white/5 active:scale-90 transition-all duration-200
```

### Status Pulse Animation (live indicator dot)
```css
@keyframes pulse-animation {
  0%   { transform: scale(0.95); opacity: 1; }
  50%  { transform: scale(1.1);  opacity: 0.7; }
  100% { transform: scale(0.95); opacity: 1; }
}
.status-pulse { animation: pulse-animation 2s infinite; }
```
HTML pattern: outer animated ring + inner solid dot, both `bg-secondary-container`.

### Toggle (On state)
```html
<div class="w-12 h-6 bg-secondary-container rounded-full flex items-center px-1">
  <div class="w-4 h-4 bg-white rounded-full translate-x-6"></div>
</div>
```

---

## 6. LAYOUT CONVENTIONS

- **Max content width:** `max-w-screen-xl mx-auto`
- **Header height:** `h-16` (64px), sticky, `z-50`
- **Bottom nav:** fixed, `backdrop-blur-xl`, `border-t border-white/10`, `pb-safe`
- **Body bottom padding:** `pb-32` to clear fixed bottom nav
- **Grid for stat cards:** `grid grid-cols-2 md:grid-cols-4 gap-gutter`

---

## 7. ICON SYSTEM

Uses **Material Symbols Outlined** (Google Fonts).
```html
<link href="https://fonts.googleapis.com/css2?family=Material+Symbols+Outlined:wght,FILL@100..700,0..1&display=swap" rel="stylesheet"/>
```
Default variation settings:
```css
.material-symbols-outlined {
  font-variation-settings: 'FILL' 0, 'wght' 400, 'GRAD' 0, 'opsz' 24;
}
/* Filled variant (e.g. active heart icon): */
style="font-variation-settings: 'FILL' 1;"
```

---

## 8. TAILWIND CONFIG SNIPPET

Paste into `tailwind.config`:
```js
theme: {
  extend: {
    colors: {
      "surface":                  "#131313",
      "surface-dim":              "#131313",
      "surface-container-lowest": "#0e0e0e",
      "surface-container-low":    "#1c1b1b",
      "surface-container":        "#201f1f",
      "surface-container-high":   "#2a2a2a",
      "surface-container-highest":"#353534",
      "surface-variant":          "#353534",
      "surface-bright":           "#393939",
      "primary":                  "#ffffff",
      "on-primary":               "#2f3131",
      "on-surface":               "#e5e2e1",
      "on-surface-variant":       "#c4c7c8",
      "outline":                  "#8e9192",
      "outline-variant":          "#444748",
      "secondary-container":      "#de0541",
      "on-secondary-container":   "#fff1f1",
      "secondary":                "#ffb3b5",
      "on-tertiary-container":    "#9436c3",
      "inverse-surface":          "#e5e2e1",
      "inverse-on-surface":       "#313030",
      "error-container":          "#93000a",
      "on-error-container":       "#ffdad6",
    },
    borderRadius: {
      "DEFAULT": "0.25rem",
      "lg":      "0.5rem",
      "xl":      "0.75rem",
      "full":    "9999px",
    },
    spacing: {
      "unit":                     "8px",
      "gutter":                   "16px",
      "container-padding-mobile": "16px",
      "container-padding-tablet": "24px",
      "section-gap":              "32px",
    },
    fontSize: {
      "display-lg":        ["48px", { lineHeight: "56px",  letterSpacing: "-0.02em", fontWeight: "800" }],
      "display-lg-mobile": ["40px", { lineHeight: "48px",  fontWeight: "800" }],
      "headline-lg":       ["32px", { lineHeight: "40px",  letterSpacing: "-0.01em", fontWeight: "700" }],
      "headline-md":       ["24px", { lineHeight: "32px",  fontWeight: "700" }],
      "body-lg":           ["18px", { lineHeight: "28px",  fontWeight: "400" }],
      "body-md":           ["16px", { lineHeight: "24px",  fontWeight: "400" }],
      "label-lg":          ["14px", { lineHeight: "20px",  letterSpacing: "0.05em", fontWeight: "600" }],
      "label-sm":          ["12px", { lineHeight: "16px",  letterSpacing: "0.05em", fontWeight: "500" }],
    },
  }
}
```

---

## 9. QUICK REFERENCE — DO / DON'T

| DO                                              | DON'T                                  |
|-------------------------------------------------|----------------------------------------|
| Use `secondary-container` (#de0541) for 1 key accent per screen | Scatter red everywhere |
| Use glass cards with subtle white borders       | Use solid opaque backgrounds on cards  |
| Use `opacity-60` + `text-on-surface-variant` for inactive states | Use full opacity grey text |
| Use `tracking-widest` + `uppercase` on labels  | Use default case for metadata labels   |
| Add `active:scale-95` to all interactive elements | Skip press feedback on buttons      |
| Use `backdrop-blur-xl` on nav/overlays          | Use solid opaque navbars               |
| Use `tabular-nums` on any live number display   | Let numbers shift width during updates |
