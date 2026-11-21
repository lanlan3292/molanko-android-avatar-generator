# Accessibility Statement

[简体中文](./ACCESSIBILITY.zh-CN.md)

This statement describes the accessibility features currently supported by the app and available ways to use them.

## Supported Accessibility Features

- **Languages and Layout Direction:** The interface supports Arabic (right-to-left), English, and Simplified Chinese. When supported by the device, Android's per-app language settings can be used to change the app's language.
- **Light and Dark Themes:** Follows the system theme.
- **Screen Readers:** Major actions provide readable labels, such as Select Skin, Fetch Skin Online, Save, and Regenerate.
- **Semantic Controls:** Option panels are presented as buttons with expanded or collapsed states. Outline radius and color options provide appropriate semantics, as do radio buttons and switches.
- **Keyboard and Switch Access:** Controls use standard Android/Jetpack Compose components and can be accessed through the Android keyboard, Switch Access, and other focus-based input methods. Text fields support the keyboard's Done action.
- **Visual Accessibility:** The interface uses Material 3 components and supports system-configured font scaling and color contrast settings on Android.

## Current Limitations

- The preview does not describe the characters, colors, or other visual details of the generated avatars.
- The app relies on the accessibility behavior of Material 3 components, Android system image and document pickers, the keyboard, and the screen reader in use.

## Reporting Accessibility Issues

If a control lacks a label, cannot be accessed using your input method, has insufficient contrast, or provides feedback that is difficult to perceive, please report the issue through the project's issue tracker.

Screenshots or video recordings may help us identify and investigate the problem.

This statement describes the app's current implementation and does not imply compliance with any specific accessibility standard.
