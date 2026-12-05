# Design system — iron and ember

Lift Up's structure comes from the design system it shares with Foodprint: a
calm canvas with white cards and ink-black actions. Its colour is its own: a
steel-to-ember gradient behind the numbers that matter, an ember accent, and a
dark iron card for a running workout. Dark mode keeps the same roles.

Train (`ui/screens/train/`) is the reference implementation. Match it.

Match system is the default; You → Appearance offers Light, Dark and Match system.

## 0. Lift Up's own intentions

The look is shared with Foodprint; the **layout and behaviour are not**. Foodprint
is opened every hour to add something, so it is a daily dashboard with an
"add what?" chooser. Lift Up is opened about four times a week, at the gym door,
to start the next workout — and in between sets, out of breath. Where a shared
pattern fights that, the gym wins. Sections 1–9 apply only where they don't
contradict this one.

**Intentions**

1. **Built for the middle of a set.** The logger is the product. Weight and reps
   are the biggest thing on it; every mid-workout action (tick, rest, add set,
   finish) sits in the bottom third, under the thumb.
2. **Colour is earned.** At rest the logger is greyscale. Colour arrives when
   work is done — a ticked set, a finished exercise, a record.
3. **Records are the reward.** A PR is the one celebration: accent colour, a
   distinct haptic, a beat on the summary. No confetti for streaks, no points.
4. **Start beats plan.** Starting a workout is the most frequent action and
   takes one tap. Making a plan happens once every few months and sits at the
   foot of a list, never beside Start.
5. **Lifter shorthand.** `80 × 6`, `4 × 6–8`, `e1RM`. Short, plain copy; no
   "great job!".

**Layout** (taken from the pre-revamp structure, in the new look)

- **Tabs: Train · Progress · You.** History is a page under Train, not a
  tab.
- **Lightning button beside the bar**: tap starts a **Quick log** at once; while a workout is
  running it resumes it instead. Long-press opens the plan chooser.
- **Train** (the start screen), top to bottom: header `Train` + the round
  person button (switches to the You tab, as on Foodprint's Today) · live card
  (only while running) · **Up next** — the plan after the one you last trained,
  in list order, with a full-width Start · the week hero · plans, each with its
  own Start · `New plan`, `Templates` and `Reorder` as text buttons at the
  list's foot · the **streak** (weeks in a row on target, this week as seven
  discs) · **Your rhythm**: the last 18 weeks as a heatmap, each day
  shaded by sets done · **History**: the three newest sessions and `All sessions`,
  which opens the History page (sessions by training week) · the closing
  quote. The plan list's order is the rotation; Reorder plans (drag) changes
  it. No muscle map or greeting.
- **Progress** (tab): **Lifts** — the period's most-trained exercises with their best e1RM and
  change — then volume, muscles, the stat tiles (on target, training days,
  volume, muscles trained) and calendar. `All exercises` opens the library.
- **You** (tab): profile card, training settings, Exercises, Plan templates,
  Data & backup (laid out as Foodprint's: Google Drive export/import,
  automatic backup, plans, delete data — templates live only under Library),
  appearance and haptics.
- **Logger dock**: one flat row fixed to the bottom edge (card fill, top
  hairline, no shadow): rest ring · workout clock · Pause · Finish. Tap the
  ring to rest; while resting a tap opens Focus, and a long-press restarts the
  rest from zero. Sets done show only in the top bar.
- **Focus** (logger top bar's focus icon, or the dock ring while resting): one
  full screen with the current set (exercise, `Set 3 of 4`, weight × reps —
  editable, never auto-ticked), the rest ring with −15 / Skip / +15 under it,
  and `Next exercise` · `Complete set` at the foot. Next exercise skips the
  exercise's unticked sets and keeps ticked ones. All settled → Finish.
- **Skip vs End**: an exercise is "skipped" only if none of its sets is ticked. Once one
  is, stopping it is `End exercise` (undo: `Resume exercise`), its folded row shows a
  muted ✓ with `2/4`, and Finish counts the rest as `3 sets not done`.

## 1. Cards on a canvas

- The page is `background` (`#F4F4F7` light / `#0B0B0E` dark). Content sits in
  cards: `Section(title, trailing) { … }` for a titled card, `AppCard` for an
  untitled one. 24dp corners, `cardColor()` fill, no border, no shadow.
- Inside a sheet, cards switch to `AppExtras.cardInSheet` automatically
  (`AppSheet` / `AppModalSheet` provide it). Always use `AppModalSheet`, never
  Material's `ModalBottomSheet` directly.
- 12dp (`Spacing.m`) between cards on a page.
- Every section states its total in the same place: the `trailing` slot.

## 2. Type — pick a style by its job, never by its size

**Manrope** for headlines and figures, **Inter** for text — both bundled as
trimmed variable fonts (`res/font`, `ui/theme/Type.kt`), the same files as
Foodprint, so the first frame already has them. No
`fontSize =` overrides in screens.

| Job | Style |
|---|---|
| The one hero figure on a screen | `numberXXL` (52) |
| A sheet's live readout | `numberXL` (36) |
| A figure in a card | `numberL` (24) |
| A figure in a dense row or grid | `numberM` (17) |
| Page title (tabs, onboarding) | `headline` (28) |
| Sheet title | `titleL` (20) |
| Card title, list item, pushed-page title | `titleM` (16) |
| Paragraphs, inputs | `body` (15) |
| Secondary lines, captions, units | `bodyS` (13) |
| Buttons | `button` (15) |
| Chips, tabs, pills | `label` (13) |
| Label above a figure or field | `eyebrow` (12) |

- Any "label over a number" uses `Metric(label, value, unit, size)` — so the
  same kind of number is always the same size.
- Numbers use comma grouping: `grouped(2468)` → `2,468` (`ui/format/Format.kt`).
  Never format by hand.
- Animate hero figures with `AnimatedCount`. Numeric styles carry `tnum`.

## 3. Colour roles

| Role | Slot | Use |
|---|---|---|
| Ink | `primary` | Buttons, the lightning button, selected toggles/chips/tabs |
| Positive | `secondary` | Ticked sets, a met target, "done" ticks |
| Accent (ember) | `tertiary` | Today in charts, records, changed values |
| Effort (red) | `error`, `Effort` | Failure sets, drops — `Effort` is per theme |
| Volume | `AppTheme.extras.heat` | The training-volume ramp: body map, calendar, rank bars |

- **Contrast**: every text colour clears **4.5:1** on what it sits on, in both
  themes, including on the hero gradient (check against its darkest blob). Live
  values were measured when the palette was set; re-measure when changing one.
- **Hero gradient**: `Modifier.meshGradient()` + `dotTexture()` — the
  steel-to-ember field behind a screen's one hero (Train's week, the profile card,
  onboarding art). It takes a `parallax` scroll offset. At most one per screen.
- **Concept tiles**: `Rich.*`, one hue per thing we measure — Volume, Records,
  Duration, Sets, Sessions, Rest, Body, Muscles, Streak. The hues are the
  original pastels at about half their saturation: quiet colour, not candy.
  Each has a soft `brush` and a deep `ink` at 5:1 or better on it. A concept
  keeps its hue everywhere (the onboarding art included); colour goes on the
  **details, not the background**.
- **Live-workout card**: `LiveCardBrush` inside `DarkIsland { }` — iron with an
  ember glow, dark in both themes, so a running workout outranks everything
  on Train. `DarkIsland` gives its content the dark scheme's text and inks.
- **Dot texture**: `Modifier.dotTexture()` — only on gradient surfaces (the
  hero, the streak tile, onboarding art); it fades across the card.
- **Icon discs** (`Pastel.*`, `PastelIcon`) use the same muted hues, for small
  icon discs only.
- Small controls on any background: `softFill()` — it picks grey on white and
  white on grey so chips, steppers and toggle tracks always contrast.

## 4. Icons

Lucide (`com.composables:icons-lucide`) everywhere: `Lucide.Plus`,
`Lucide.ChevronRight`, … Put an icon on a `PastelIcon` disc when it labels a
row or card. Don't mix in Material icons.

## 5. Components

Use these; don't hand-roll a variant.

| Need | Component |
|---|---|
| Titled card / untitled card | `Section` / `AppCard` |
| Bento tile | `RichTile` (gradient) or a plain card |
| Label + figure | `Metric` |
| Primary / secondary / text action | `AppButton` / `AppOutlinedButton` / `AppTextButton` |
| Text input / search | `AppTextField` / `AppSearchField` |
| Number input | `NumberField`, `Stepper` (round) |
| On/off | `AppSwitch` |
| One-of-N, short labels | `ExclusiveButtonGroup` (sliding ink pill) |
| One-of-N, long labels | `OptionList` / `OptionRow` (full-width rows, check, no radio circle) |
| Muscles trained | `BodyMap` / `BodyDiagram` + `heatFill(levels, heatRamp())` |
| Sheet | `AppSheet` / `AppModalSheet` (+ `SheetTitleRow`) |
| Icon disc | `PastelIcon`, `RoundIconButton` |
| Nothing here yet | `EmptyState` |

Small controls take `softFill()`, which picks grey on a white card and white
on grey — never hard-code a control's fill.

## 6. Navigation

- Three tabs — Train, Progress, You — in a floating **frosted-glass** pill
  bar (Haze backdrop blur), with a round ink lightning button beside it: tap starts a quick
  log (or resumes the one running), long-press picks a plan. The selected tab
  is an ink capsule that grows to show its label.
- Tab screens pad their scrolling content by `bottomBarClearance()`.
- Pushed pages use `AppTopBar(onBack = …)`: round back button, centred title.
  Tab screens use the large left-aligned headline.

## 7. Motion

Small and quick, never in the way:

- `Modifier.staggerIn(index)` — cards fade up on first show, 60ms apart, once.
- `Modifier.pressable { }` — tappable cards sink to 96% while pressed.
- Meters and chart bars grow from zero; toggles and chips animate their fill;
  the segmented pill slides.
- The hero's gradient and dots drift at a fraction of the scroll (parallax).
- Tab switches fade through; pushes slide.

**Haptics** (`ui/Haptics.kt`, through Compose's `LocalHapticFeedback`, so the system
touch-feedback intensity applies). The You switch swaps in a no-op provider at the root, which
silences Material 3's own haptics too. Earned only when the eyes may be off the screen or touch
is the only feedback, never for the sake of it:

- `confirm` (heavy): something big lands, often unseen. Rest over, a new PR, workout saved,
  onboarding done.
- `toggle` (click): a set ticked or unticked, in the list, Focus or auto-tick. Firmer than `light`.
- `reorder` (click): each step of a drag (pick-up and every slot passed).
- `light` (tick): a discrete value under the thumb (stepper, segmented, option lists, chips,
  switches, checkboxes, set type), mid-workout actions (rest ±, start/skip rest, add set,
  remove with undo), long-press, tabs, Start / Resume, Add on the picker and templates.
- None: row navigation and back, opening a sheet, menu or system picker, a mode switch the
  screen shows plainly (reorder on/off), Save that closes a screen, text entry.
- Shared controls (`AppSwitch`, `Stepper`, `OptionList`/`OptionGrid`, `ExclusiveButtonGroup`,
  `FilterChip`) play their own cue, so callers don't add one.

## 8. Spacing and geometry

- Spacing: `4 · 8 · 12 · 16 · 20 · 24 · 32` via `Spacing.*`. Raw `.dp` is for
  sizes, not gaps.
- Radii: `Radius.sm` 10, `md` 16 (inputs, tiles), `lg` 24 (cards), `sheet` 28,
  `pill` for buttons, chips, toggles and the nav bar.

## 9. A control's size token is a minimum, never a height

`heightIn(min = Sizes.button)`, not `height(Sizes.button)`. The system font
scale runs from 0.85 to 2.0; a fixed height crops text rather than shrinking
it. Sheets pass `skipPartiallyExpanded = true` (the `AppModalSheet` default)
so a tall sheet cannot open with its footer off-screen.
