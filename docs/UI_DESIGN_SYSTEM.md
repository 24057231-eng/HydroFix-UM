# UI design system

[HydroFix UM](../README.md)

Start with [themes.xml](../app/src/main/res/values/themes.xml) for shared Material components and [styles.xml](../app/src/main/res/values/styles.xml) for HydroFix variants. `Theme.HydroFixUM` inherits `Base.Theme.HydroFixUM`. Profile → Settings → Appearance switches between System default, Light and Dark.

## Colors

Use `@color/name` in XML and `getContext().getColor(R.color.name)` in a custom view. [Light colors](../app/src/main/res/values/colors.xml) supply the defaults. [Night colors](../app/src/main/res/values-night/colors.xml) override them under the same names. For example, `surface_white` becomes a dark card surface in night mode. Add both variants when introducing a theme-dependent color.

| Resource | Use |
| --- | --- |
| `primary_blue`, `primary_light` | Main actions, progress and soft highlights |
| `on_primary`, `action_text` | Content on a filled button and text on an outlined button, respectively |
| `accent_teal`, `impact_text` | Positive accents and readable impact text |
| `bg_off_white`, `surface_white` | Screen background and raised surfaces |
| `text_primary`, `text_secondary`, `border_gray` | Headings and body, hints and captions, borders and dividers |
| `navigation_highlight` | Selected icon background in the floating bar |
| `impact_savings`, `impact_loss_surface` | Blue savings card with white content and the loss card surface |
| `sign_out_red` | Destructive sign-out action with white text |
| `launcher_green`, `launcher_grid`, `launcher_shadow` | Launcher artwork only |

Use each status family as a set. Keep the text label visible so readers can tell states apart without relying on color.

| Meaning | Dot or accent | Pill background | Text |
| --- | --- | --- | --- |
| Open, pending or minor drip | `status_pending` | `status_pending_bg` | `pending_text` |
| In progress or moderate leak | `status_progress` | `status_progress_bg` | `progress_text` |
| Fixed | `status_fixed` | `status_fixed_bg` | `fixed_text` |
| Urgent or burst pipe | `status_urgent` | `status_urgent_bg` | `urgent_text` |

[State selectors](../app/src/main/res/color) supply `action_fill` and `action_label` for enabled and disabled buttons and `field_stroke` for focused and idle fields. Use the component styles below to inherit these states. For dynamic badges, follow `styleBadge()` in [DashboardView](../app/src/main/java/com/ecocodelabs/hydrofixum/dashboard/DashboardView.java).

## Styles and dimensions

Apply `style="@style/…"` to the matching widget. For typography alone use `android:textAppearance="@style/TextAppearance.HydroFix.Body"`. Explicit attributes on a view override its style.

| Style | Widget and purpose |
| --- | --- |
| `TextAppearance.HydroFix.Title` / `HydroTitle` | Screen heading, 24sp |
| `TextAppearance.HydroFix.SectionHeading` / `HydroHeading` | Section heading, 18sp |
| `TextAppearance.HydroFix.Body` / `HydroBody` | Body copy, 14sp |
| `TextAppearance.HydroFix.Caption` / `HydroCaption` | Secondary details, 12sp |
| `HydroCardTitle`, `HydroProfileName` | Card label, 16sp, and profile name, 18sp |
| `Widget.HydroFix.PrimaryButton` / `HydroButton` | Filled MaterialButton for the main action |
| `Widget.HydroFix.OutlinedButton` / `HydroButton.Outlined` | Secondary MaterialButton. The Hydro variant adds a surface fill |
| `Widget.HydroFix.Card` | Elevated MaterialCardView with border. Add padding to its content |
| `HydroCard`, `HydroListCard` | Flat padded card, or unpadded card for rows that supply their own padding |
| `HydroField` | Outlined TextInputLayout around a TextInputEditText |
| `HydroBadge` | Pill-shaped TextView. Set foreground and background tint together |
| `HydroActionRow`, `HydroDivider` | Clickable TextView with end chevron and a 1dp separator View |
| `HydroThemeOption` | RadioButton inside the appearance RadioGroup |
| `HydroDialog` | Theme overlay inherited by MaterialAlertDialogBuilder |
| `HydroNavigationIndicator` | BottomNavigationView `app:itemActiveIndicatorStyle` |
| `HydroTabPage` | ScrollView root for a tab. Allows scrolling behind the floating bar |

[dimens.xml](../app/src/main/res/values/dimens.xml) defines `screen_padding` (16dp), `spacing_section` (24dp), `spacing_card` (12dp) and `spacing_small` (8dp). The aliases `section_gap`, `component_gap` and `icon_gap` resolve to those three spacing values. Use `touch_target` or `button_height` for a 48dp minimum, `input_height` for 52dp inputs and `card_padding` for 16dp content padding. Prefer `wrap_content` with a minimum height for scalable text.

| Dimension group | Resources |
| --- | --- |
| Shape and depth | `button_radius`, `card_radius`, `card_elevation`, `badge_radius`, `input_radius` and its alias `field_radius` |
| Text sizes | `text_screen_title`, `text_section_heading`, `text_card_title`, `text_body`, `text_caption` |
| Floating controls | `navigation_height` and `navigation_clearance`. Runtime insets account for the device’s system bars |
| Responsive layouts | `report_preview_height` increases on taller screens. `impact_gauge` increases on wider screens |

Example of a pending badge inside a card. The containing layout must declare the Android XML namespace.

```xml
<com.google.android.material.card.MaterialCardView
    style="@style/HydroCard"
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    android:layout_marginTop="@dimen/section_gap">

    <TextView
        style="@style/HydroBadge"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:backgroundTint="@color/status_pending_bg"
        android:text="@string/ticket_open"
        android:textColor="@color/pending_text" />
</com.google.android.material.card.MaterialCardView>
```

For a new screen, keep labels in [strings.xml](../app/src/main/res/values/strings.xml). Check both themes and enlarged text. [MainTabs](../app/src/main/java/com/ecocodelabs/hydrofixum/MainTabs.java) handles keyboard and system insets for tab pages. Avoid adding another fixed navigation spacer.
