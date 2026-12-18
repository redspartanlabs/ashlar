# Changelog

## Unreleased

### Changed

- Modal and Drawer are styled by Ashlar's own CSS (`components/overlay.css`, the
  internal primitives they share, plus `modal.css` and `drawer.css`) instead of
  Tailwind utility classes. Their template parameters and defaults, markup
  structure, ARIA and `data-*` hooks are unchanged, except as listed below. Each
  was compared against its previous Tailwind rendering in headless Chrome, in
  all 22 showcase configurations, with Tailwind present and removed: computed
  styles, motion, skin hooks, and pixels (exactly).
- `ModalSize.maxWidthClass()`, `DrawerStyles.alignment()`, `border()` and
  `closedTransform()` keep their names and signatures and now return Ashlar
  classes (`ash-modal__dialog--sm|md|lg`, `ash-drawer--left|right`,
  `ash-drawer__panel--left|right`).
- The open and closed state is no longer expressed with classes. A closed root
  carries the `hidden` attribute (it was the `hidden` class), and `data-state`
  (`closed` or `open`) on the root selects the visual state (the scripts used
  to toggle `opacity-*`, `scale-*` and `translate-*` classes). Code that read
  those classes to tell whether an overlay is open should read `hidden` or
  `data-state` instead.
- Modal and Drawer now coordinate through an internal module, `overlay.js`,
  served next to `modal.js` and `drawer.js` (which import it). When several
  overlays are open: the one opened last paints on top (an inline
  `--ash-overlay-stack` raises it, capped below the toast region); Escape and
  Tab go to the topmost one only, so one Escape closes one overlay and a
  topmost Modal that does not close on Escape is not bypassed; the page stays
  locked until the last overlay closes and its own inline `overflow` is then
  restored exactly; and restoring focus never moves it behind an overlay that
  is still open. An Escape that belongs to an open Popover, Tooltip, Dropdown
  Menu, Select, Combobox or Date Picker inside the topmost overlay closes only
  that popup.
- A Drawer now restores an inline `overflow` the page itself had set on
  `<body>` when it closes (it used to remove the property).
- An exit is over when every one of its transitions has finished, with a
  fallback read from the computed CSS instead of a fixed 200ms. A Modal closed
  before its first frame is hidden at once instead of staying mounted,
  invisible, for 250ms.
- Tooltip and Popover are styled by Ashlar's own CSS (`components/tooltip.css`
  and `components/popover.css`) instead of Tailwind utility classes. Their
  template parameters and defaults, markup structure, ARIA, `data-*` hooks,
  placement fallbacks, 150ms show delay and 150ms transitions, viewport nudge
  and clipping behavior are unchanged. Each was compared against its previous
  Tailwind rendering in headless Chrome, in all 22 showcase configurations,
  with Tailwind present and removed: computed styles, motion, skin hooks, and
  pixels (exactly). They remain independent of Modal and Drawer's `overlay.js`;
  an open Tooltip or Popover inside a Modal or Drawer still owns the first
  Escape.
- `TooltipStyles.position()`, `TooltipStyles.arrow()` and
  `PopoverStyles.position()` keep their names and signatures and now return
  Ashlar classes (`ash-tooltip__bubble--top|right|bottom|left`,
  `ash-tooltip__arrow--top|right|bottom|left`,
  `ash-popover__surface--top|right|bottom|left`).
- The open and closed state is no longer expressed with classes. A closed
  Tooltip bubble or Popover surface carries the `hidden` attribute (it was the
  `hidden` class), and `data-state` (`closed` or `open`) on the bubble or the
  surface itself selects the visual state (the scripts used to toggle
  `opacity-*` and `scale-*` classes). Code that read those classes to tell
  whether a Tooltip or Popover is open should read `hidden`, `data-state`, or
  the trigger's `aria-expanded` (Popover) and `aria-describedby` (Tooltip).
- Dropdown Menu is styled by Ashlar's own CSS (`components/dropdown-menu.css`
  and `components/dropdown-menu-item.css`) instead of Tailwind utility classes.
  Its template parameters and defaults, markup structure, generated ids, ARIA,
  `data-*` hooks, placement (no viewport correction, as before) and 150ms
  transitions are unchanged; the trigger's label and decorative icon now sit in
  `ash-*` wrapper classes. It was compared against its previous Tailwind
  rendering in headless Chrome, in all 22 showcase configurations, with
  Tailwind present and removed: computed styles, motion, skin hooks, and pixels
  (exactly). It remains independent of Modal and Drawer's `overlay.js`; an open
  Dropdown Menu inside a Modal, a Drawer or a Popover still owns the first
  Escape. The trigger now owns its drop shadow in
  `--ash-dropdown-menu-trigger-shadow`, so each showcase skin flattens it with
  one rule on `.ash-dropdown-menu__trigger` (it used to reach Tailwind's
  `shadow-sm` class), as for Button and Toggle.
- The Dropdown Menu's open and closed state is no longer expressed with classes.
  A closed menu carries the `hidden` attribute (it was the `hidden` class),
  `data-state` (`closed` or `open`) on the menu selects its visual state, and
  `data-state` on the chevron turns it (the script used to toggle `opacity-*`,
  `scale-*` and `rotate-180` classes). Code that read those classes to tell
  whether a menu is open should read `hidden`, `data-state`, or the trigger's
  `aria-expanded`.
- Theme Toggle is styled by Ashlar's own CSS (`components/theme-toggle.css`)
  instead of Tailwind utility classes. Its template parameter (`id`), markup
  structure, `aria-pressed`, `data-theme-toggle*` hooks, the theme it shows and
  stores, its following of the system color scheme when nothing is stored,
  keyboard and focus behavior, and 150ms color transition are unchanged; the
  two icon wrappers and the label now carry `ash-theme-toggle__icon` and
  `ash-theme-toggle__label`, and the icons use `ash-icon--sm`. It was compared
  against its previous Tailwind rendering in headless Chrome, in all 22
  showcase configurations, with Tailwind present and removed: computed styles,
  motion, skin hooks, and pixels (exactly), and its behavior was run side by
  side with the previous script on the same trusted input. The button now owns
  its drop shadow in `--ash-theme-toggle-shadow`, so each showcase skin
  flattens it with one rule on `.ash-theme-toggle` (it used to reach
  Tailwind's `shadow-sm` class), as for Button, Toggle and Dropdown Menu.
- The Theme Toggle's icon visibility is no longer expressed with a class.
  `theme.js` sets and clears the `hidden` attribute on the two icon wrappers
  (it used to toggle the `hidden` class), and the dark icon's wrapper is
  rendered with `hidden`. Code that read the `hidden` class on those wrappers
  should read the `hidden` attribute instead.
- Toast and Toast Region are styled by Ashlar's own CSS (`components/toast.css`)
  instead of Tailwind utility classes. Their template parameters and defaults,
  markup structure, `data-toast*` hooks, ARIA and live-region announcements,
  auto-dismiss timing (including the pause on hover and focus), stacking,
  swipe-to-dismiss, Escape handling and the 200ms entry and exit transition are
  unchanged; the card, its parts and the region now carry `ash-toast`,
  `ash-toast--success|info|warning|danger|neutral`, `ash-toast__icon`,
  `ash-toast__content`, `ash-toast__title`, `ash-toast__message`,
  `ash-toast__actions`, `ash-toast__close` and `ash-toast-region`, and the
  screen-reader label and the two announcers use `ash-sr-only`. It was compared
  against its previous Tailwind rendering in headless Chrome, in all 22
  showcase configurations, with Tailwind present and removed: computed styles,
  motion (a swipe's inline `transform` still adds to the state's own offset and
  is still transitioned), skin hooks, and pixels (exactly, with the close
  button's hover, keyboard focus and press made by real input), and its
  behavior was run side by side with the previous script on the same trusted
  input.
- `ToastStyles.container()` and `ToastStyles.icon()` keep their names and
  signatures and now return Ashlar classes (`ash-toast ash-toast--<variant>`
  and `ash-toast__icon`). The variant's colors now come from the container's
  modifier, so `icon()` returns the same class for every variant.
- A Toast's title and message are hidden with the `hidden` attribute when they
  are empty, and `toast.js` sets and clears that attribute on a toast
  `showToast()` creates (it used to toggle the `hidden` class). The open and
  closed state is still `data-toast-state` (`hidden`, `closed` or `open`).
  Code that read the `hidden` class on a toast's title or message should read
  the `hidden` attribute instead.

- Combobox is styled by Ashlar's own CSS (`components/combobox.css`, with the
  internal list primitives in `components/listbox.css`, and the field chrome it
  shares with Text Input, Number Input, Textarea and Search Input in
  `components/field.css`) instead of Tailwind utility classes. Its template
  parameters and defaults, markup structure, ARIA wiring, `data-combobox-*`
  hooks, keyboard and mouse behavior, filtering, the hidden `<select>` that
  submits and validates, Escape handling (one Escape closes only the list), the
  scroll-bar press fix, the 150ms open and close transition and its
  reduced-motion behavior are unchanged; the parts now carry `ash-field`,
  `ash-combobox`, `ash-combobox__input`, `ash-combobox__chevron`,
  `ash-listbox`, `ash-listbox__option`, `ash-listbox__label`,
  `ash-listbox__check` and `ash-listbox__empty`, and the hidden select and the
  status line use `ash-sr-only`. It was compared against its previous Tailwind
  rendering in headless Chrome, in all 22 showcase configurations: computed
  styles, motion, skin hooks and pixels (exactly, every state made by real
  input), and its behavior was run side by side with the previous script on the
  same trusted input. It now needs `ashlar.css` (it no longer works with
  Tailwind's utilities alone).
- The Combobox's open and closed state is no longer expressed with classes. The
  list carries the `hidden` attribute when closed (it was the `hidden` class)
  and `data-state` (`closed` or `open`) selects its visual state (the script
  used to toggle `opacity-*` and `scale-*` classes); the chevron's `data-state`
  replaces `rotate-180`; and the "No matching options" row and the error
  paragraph are shown and hidden with the `hidden` attribute. Code that read
  those classes to tell whether a Combobox is open, or whether its error is
  shown, should read `hidden` or `data-state` instead.
- `data-combobox-error-classes` is removed from the Combobox's input, and the
  script no longer swaps class lists. The invalid look is drawn from
  `aria-invalid="true"`, as Text Input's is.
- A Combobox rendered with `error = true` and a message now shows the red error
  border, hover and focus ring from the first paint. Before, it announced
  `aria-invalid="true"` and showed the message but kept the normal border, and
  turned red only after the first native `invalid` event. A Combobox with
  `error = true` and no message is styled the same way (it still renders no
  message, as before). `aria-describedby`, the error message rules and native
  validation are unchanged.
- Select is styled by Ashlar's own CSS (`components/select.css`, with the
  internal list primitives in `components/listbox.css` and the field chrome in
  `components/field.css`, both shared with Combobox) instead of Tailwind utility
  classes. Its template parameters and defaults, markup structure, ARIA wiring,
  `data-select-*` hooks, keyboard and mouse behavior, type-ahead, the hidden
  `<select>` that submits and validates, native validation timing (the error
  appears on the first native `invalid` event, never before), Escape handling
  (one Escape closes only the list), the scroll-bar press fix, the clear
  button, the 150ms open and close transition and its reduced-motion behavior
  are unchanged; the parts now carry `ash-field`, `ash-select`,
  `ash-select__trigger`, `ash-select__value`, `ash-select__chevron`,
  `ash-select__clear`, `ash-listbox`, `ash-listbox__option`,
  `ash-listbox__label` and `ash-listbox__check`, and the hidden select and the
  status line use `ash-sr-only`. The trigger keeps the page's own text size (it
  never had `text-sm`, unlike the other fields). It was compared against its
  previous Tailwind rendering in headless Chrome, in all 22 showcase
  configurations: computed styles, motion, skin hooks and pixels (exactly,
  every state made by real input), including the navbar's skin Select and the
  Filter Bar's Selects, and its behavior was run side by side with the previous
  script on the same trusted input. It now needs `ashlar.css` (it no longer
  works with Tailwind's utilities alone).
- The Select's open and closed state is no longer expressed with classes. The
  list carries the `hidden` attribute when closed (it was the `hidden` class)
  and `data-state` (`closed` or `open`) selects its visual state (the script
  used to toggle `opacity-*` and `scale-*` classes); the chevron's `data-state`
  replaces `rotate-180`; the clear button and the error paragraph are shown
  and hidden with the `hidden` attribute; and the value's `data-state`
  (`placeholder` or `chosen`) replaces the `text-slate-400` and
  `dark:text-slate-500` classes that marked "nothing chosen yet". Code that
  read those classes should read `hidden` or `data-state` instead.
- `data-select-error-classes` is removed from the Select's trigger, and the
  script no longer swaps class lists. The invalid look is drawn from
  `aria-invalid="true"`, as Text Input's and Combobox's are, with the Select's
  dark-mode red-400 hover border kept.
- Each of the ten skins gains one additive rule that gives the Select's
  placeholder (`[data-select-value][data-state="placeholder"]`) the same
  contrast floor it gave the class `text-slate-400`; the existing rules are
  unchanged.
- Date Picker is styled by Ashlar's own CSS (`components/date-picker.css`, with
  the field chrome in `components/field.css`) instead of Tailwind utility
  classes, including the calendar cells its script builds. Its template
  parameters and defaults, markup structure, ARIA wiring, `data-date-picker-*`
  hooks, date calculations, `change` events, keyboard, mouse and focus
  behavior, the hidden input that submits and validates, and native validation
  timing are unchanged; the parts now carry `ash-field`, `ash-date-picker` and
  `ash-date-picker__*` classes, and the hidden input and the status line use
  `ash-sr-only`. It was compared against its previous Tailwind rendering in
  headless Chrome in all 22 showcase configurations: computed styles and pixels
  (exactly, every state made by real input), except for the dark-mode colors
  below, and its behavior was run side by side with the previous script on the
  same trusted input. It now needs `ashlar.css` (it no longer works with
  Tailwind's utilities alone).
- The Date Picker's state is no longer expressed with classes. The calendar,
  the clear button, the weekday row and the error paragraph are shown and
  hidden with the `hidden` attribute (it was the `hidden` class); `data-state`
  (`placeholder` or `chosen`) on the value replaces the `text-slate-400` and
  `dark:text-slate-500` classes; `data-view` (`day`, `month` or `year`) on the
  grid and `data-tone` (`selected`, `current`, `disabled` or `default`) on each
  cell replace the class lists the script wrote. Code that read those classes
  should read the attributes instead.
- `data-date-picker-error-classes` is removed from the Date Picker's trigger,
  and the script no longer swaps class lists. The invalid look is drawn from
  `aria-invalid="true"`, with the dark-mode red-400 hover border kept.
- Each of the ten skins gains one additive rule that gives the Date Picker's
  placeholder (`[data-date-picker-value][data-state="placeholder"]`) the same
  contrast floor it gave the class `text-slate-400`.
- Date Range Picker is styled by Ashlar's own CSS
  (`components/date-range-picker.css`, with the field chrome in
  `components/field.css` and the two Date Pickers' own styling) instead of
  Tailwind utility classes. Its template parameters and defaults, markup
  structure (the `<fieldset>`, `<legend>`, the two Date Pickers and the
  connector between them), ARIA wiring, `data-date-range-*` hooks, `change`
  and submit behavior, and the way each picker's limits follow the other's
  value are unchanged; the wrapper now carries `ash-field`,
  `ash-date-range-picker` and `ash-date-range-picker__*` classes. It was
  compared against its previous Tailwind rendering in headless Chrome in all
  22 showcase configurations, with Tailwind present and removed: computed
  styles and pixels (exactly, every state made by real input), at viewport
  widths of 375, 639, 640, 641 and 1280 pixels, and its behavior was run side
  by side with the previous script on the same trusted input. It now needs
  `ashlar.css` (it no longer works with Tailwind's utilities alone).
- The Date Range Picker's error paragraph (`data-date-range-error`) is shown
  and hidden with the `hidden` attribute (it was the `hidden` class), and
  `date-range-picker.js` sets that attribute instead of toggling the class.
  Code that read the class to tell whether the range error is showing should
  read `hidden` instead.
- The Date Range Picker's connector arrow is sized with `ash-icon--sm` (it was
  `h-4 w-4`).
- Filter Bar is styled by Ashlar's own CSS (`components/filter-bar.css`) instead
  of Tailwind utility classes. Its `content` and `label` parameters and default,
  its markup structure (the `<fieldset>`, its visually hidden `<legend>` and the
  row) and its accessible name are unchanged; the three elements now carry
  `ash-filter-bar`, `ash-sr-only` and `ash-filter-bar__row`. It was compared
  against its previous Tailwind rendering in headless Chrome at viewport widths
  of 375, 639, 640 and 1280 pixels, in the showcase's configurations and, in
  light and dark with no skin and with Foundry, with Tailwind removed: computed
  styles and pixels (exactly). It now needs `ashlar.css`.
- What changes for an application that uses Filter Bar:
  - A width or margin utility class on a direct child (`w-64`, `mb-4`) now takes
    effect. Before, Filter Bar's own classes overrode it.
  - The 0.75rem gap, the 12rem column and the 40rem boundary are fixed. A
    customized Tailwind spacing or breakpoint no longer changes them.
  - The hidden legend also computes `clip: rect(0, 0, 0, 0)`. Nothing visible
    changes.
  - CSS or tests that selected the previous utility classes inside a bar no
    longer match.

### Fixed

- In dark mode, the color of the Date Picker's trigger text no longer depends
  on how the value got there. A date chosen on an empty picker stayed in the
  muted placeholder color; it is now drawn like a date the server rendered. So
  is a value the server could not format but the script reads (`2026-02-30`,
  shown as March 2), which stayed muted the same way. With no skin, a cleared
  value was slate-400; it is now slate-500, like a picker that never had a
  value. These are the only visual differences from the previous rendering.
  Light mode is unchanged.
- Closing a Drawer under a Modal no longer unlocks the page while the Modal is
  open, and closing the Modal afterwards no longer leaves the page locked.
- Two stacked Modals closed by Escape no longer close together, and no longer
  can leave the page locked.
- A Drawer opened from a Modal no longer paints underneath it when it comes
  earlier in the document.
- A Tooltip whose pointer or keyboard focus comes back while it is still fading
  out is shown again, at once, from wherever its fade had got to. It used to
  stay hidden until the pointer left and came back.
- A Popover reopened and closed again in quick succession is hidden only when
  its second fade has finished. The first close's fallback timer used to hide
  it part-way through that fade.
- A click, Enter, Space or an arrow key on a Dropdown Menu's trigger while the
  menu is still fading out reopens it, from wherever its fade had got to. It
  used to be dropped for 150ms after every close, and a stale close no longer
  hides a menu that was reopened.
- Tab or Shift+Tab from the trigger of an open Dropdown Menu closes the menu,
  as Tab from one of its items already did. It used to stay open after focus
  had left it, where Escape no longer reached it; inside a Modal or Drawer that
  left Escape closing neither the menu nor the overlay.
- A second Escape pressed while a Dropdown Menu inside a Modal or Drawer is
  still fading out after the first one closes the overlay. It used to be
  consumed by the closing menu.
- Tab and Shift+Tab stay inside an open Modal or Drawer. The trap used to count
  controls the browser's Tab never reaches (any link, button or form control
  with `tabindex="-1"`, among them the hidden form control of a Select,
  Combobox or Date Picker, an unselected tab, and a Dropdown Menu's entries;
  controls in a disabled `<fieldset>`, in an `inert` subtree or with
  `visibility: hidden`), so Tab from the last real control could leave the
  overlay and Shift+Tab could land on a control that should not take focus.
  Focus on an element inside that Tab never lands on (the dialog surface after
  a click on its text, a Dropdown Menu entry) now moves to the next or previous
  control instead of leaving. A Modal now also brings back focus left outside
  it (after a click on a backdrop that does not close it, say), as a Drawer
  already did, and a `<summary>` is a Tab stop. Both components share one
  definition of what Tab may land on, in `overlay.js`. Known limitations,
  unchanged: every radio button of a group counts as a Tab stop, not only the
  group's own; a positive `tabindex` does not change the order; a
  `contenteditable` region and a scrollable region with nothing focusable in
  it are not Tab stops of the trap; and Safari's default of not moving Tab to
  links is not taken into account.
- Escape no longer goes dead, or to the wrong layer, when focus is not inside
  an open Dropdown Menu. It used to leave the menu open after a click on the
  menu's own padding or after focus was taken away; inside a Modal or Drawer
  that left Escape closing neither, and inside a Popover it closed the Popover
  around the menu first. Now a press on a part of the menu that takes no focus
  leaves focus where it was; while focus is nowhere or on an element around the
  menu, the next Escape closes the menu, only the menu, and brings focus back
  to its trigger without scrolling; a menu closes, leaving focus where it went,
  when focus moves to any other element (on the press, for a focusable control
  clicked outside it); a menu that is no longer on screen no longer keeps an
  enclosing Modal from closing; and a menu behind the Modal or Drawer on top
  leaves the Escape to it. For this, `dropdown-menu.js` listens for Escape on
  `window` in the capture phase, so a listener below `window` does not see an
  Escape taken that way. Known limitation: a menu opened by a script while
  focus stays on another control does not receive Escape. Verified in
  Chromium-based headless Chrome only.
- A Popover inside a Modal or a Drawer no longer closes when its plain text or its
  padding is pressed. The press moves focus to the dialog or panel around the
  Popover, and `popover.js` read that as focus leaving; on a plain page focus goes
  nowhere and the Popover stayed open. A press inside the Popover is now never
  taken as focus leaving, so its text can be selected, and the next Escape closes
  only the Popover (and the one after it the Modal or Drawer) instead of the whole
  overlay. Pressing outside, Tab and Shift+Tab out of the Popover, and a script
  moving focus away still close it. The press is recognized by its `mousedown`
  (a touch tap makes one too), in the capture phase, and is not prevented.
  Verified in Chromium-based headless Chrome only; touch was emulated.
- Escape on a focused Toast over an open Modal or Drawer dismisses only the toast.
  It used to close the overlay in the same keypress, because `toast.js` did not
  stop the event and `overlay.js` handled it too. Only an Escape the toast handles
  (focus inside a toast that has a close button) is stopped; for a toast without a
  close button, or with focus elsewhere, Escape still reaches the overlay. Focus
  moves as before (to the next open toast, or back to where it was), so a second
  Escape closes the overlay once focus is back inside it. A toast that dismisses
  itself no longer lets that keydown reach listeners above the toast region, with
  or without an overlay. Verified in Chromium-based headless Chrome only.
- Pressing the scroll bar of an open Select or Combobox list inside a Modal,
  a Drawer, a Popover or stacked Modals no longer closes the list. On a plain
  page it stayed open; inside an overlay the browser moved focus to the dialog
  as the press began, and the component read that as focus leaving. A press on
  the scroll bar now keeps the list open and keeps focus on the trigger or input,
  so the keyboard still works (Escape closes only the list). A Combobox no longer
  reverts its text, and no longer fires `change`, when its scroll bar is pressed.
  A press on an option, on the list's padding or anywhere outside it, a Tab,
  Escape, and a script moving focus away behave as before. Verified in
  Chromium-based headless Chrome only, with classic scroll bars (an overlay scroll
  bar takes no press); a scroll bar on the left of a right-to-left page is
  handled the same way.

### Removed

- `data-drawer-closed-class` on the Drawer root. It carried the Tailwind class
  of the closed position for `drawer.js` to read back; the placement modifiers
  now carry it, and nothing reads the attribute.

## 0.2.0 - 2026-10-17

The first release with Ashlar's own CSS. Ashlar now ships a stylesheet, and five
components are styled by it instead of by Tailwind utility classes. The other 56
components are unchanged and still need Tailwind CSS v4.

### Added

- `ashlar.css`, an assembled stylesheet packaged in the jar at
  `META-INF/resources/ashlar/css/ashlar.css`.
- A cascade-layer order declared at the top of that file
  (`properties, theme, base, ash.tokens, ash.base, ash.layout, ash.components,
  ash.skin, ash.utilities, components, utilities`), which places Ashlar's layers
  between Tailwind's `base` and `components`. The stylesheet must be imported or
  linked before Tailwind's stylesheet for that order to hold.
- Design tokens (`--ash-color-*`, `--ash-radius-*`, `--ash-space-*` and focus
  tokens). They read the matching Tailwind theme variable when one is present and
  have a fixed fallback otherwise. Dark values apply under
  `:root[data-theme="dark"]`.
- A scoped base layer (`box-sizing` for `ash-` classes and an opt-in
  `.ash-focus-ring`) with no global reset.
- Layout primitives: `.ash-container`, `.ash-stack`, `.ash-grid`, `.ash-split`
  and `.ash-cluster`.
- Utilities: `.ash-sr-only` and `.ash-truncate`.
- Components styled by Ashlar's CSS: Badge, Alert, Divider, Progress and Empty
  State. Each has `ash-*` classes and, where it has colours or sizes to
  customise, `--ash-*` custom properties.
- Documentation of the stylesheet, its import order, the layer order and the
  `data-theme="dark"` contract in the README.

### Changed

- Badge, Alert, Divider, Progress and Empty State no longer emit the Tailwind
  utility classes they used before. Their template parameters, markup structure,
  accessibility attributes and `data-*` hooks are unchanged. Each component was
  compared against its previous Tailwind rendering in headless Chrome, with
  Tailwind present and with Tailwind removed. With Tailwind present the
  comparisons found no differences. With Tailwind removed, the Progress and
  Empty State comparisons ignore a border-style difference only where that side's
  computed border width is `0px` in both renderings (the style is then
  invisible). The Empty State comparison also ignores a `box-sizing` difference
  (`border-box` with Tailwind's preflight, `content-box` without it) on
  paragraphs directly in the component's body, only where all four paddings and
  all four border widths are `0px` in both renderings. Chrome only; no pixel
  diff or manual interaction testing.
- The Java style helpers of Badge, Alert, Divider and Progress now return Ashlar
  `ash-*` class strings instead of Tailwind utility strings. Their public method
  signatures are unchanged, as the migration diffs show.
- `AlertStyles.icon`, `title` and `body` keep their signatures and their
  `AlertVariant` parameter, but no longer vary by variant: each returns one
  fixed class (`ash-alert__icon`, `ash-alert__title`, `ash-alert__body`). The
  variant is now carried by the modifier class that `AlertStyles.container`
  returns (`ash-alert--info`, `--success`, `--warning`, `--error`), which sets
  the colours those elements read. Code that compared these return values per
  variant will see the same string for every variant.
- The README no longer says that Ashlar ships no CSS.

### Compatibility

- Consumer CSS or JavaScript that selects the removed utility classes on these
  five components stops matching. Select by `ash-*` class or `data-*` hook
  instead.
- Parity with Tailwind removed does not make the components Tailwind-independent.
  Empty State still renders its icon with the Icon component, which has not been
  migrated and still emits Tailwind classes.
- Tailwind CSS v4 is still required by the 56 components that have not been
  migrated, with the `@source` and `dark` variant setup in the README. Ashlar
  is not yet independent of Tailwind.
- Browser verification was done in Chrome only.
