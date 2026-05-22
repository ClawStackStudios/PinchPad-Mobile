# Contributing Guidelines — PinchPad©™ Mobile

Thank you for planning to contribute to PinchPad Mobile! Following these guidelines ensures that changes are high-quality, secure, and maintainable.

## 🎯 Code Quality Guidelines

1. **Keep Files Small**: No files are allowed to surpass **250 lines**. If a file grows near this limit, immediately split it into modular subcomponents.
2. **State Separation**: Do not hold application state directly in the view. Use the corresponding `StateFlow` inside the feature's `ViewModel`.
3. **Jetpack Compose Guidelines**:
   - Utilize Material Design 3 theme tokens (`MaterialTheme.colorScheme`). Avoid hardcoded color values.
   - Always assign a descriptive `testTag` modifier to interactive elements.
   - Minimum tactile size of 48.dp for buttons.

## 🧪 Testing Guidelines

Verify your code changes with standard tasks:
- Compile applet check: `gradle assembleDebug`
- Execute unit test suite: `gradle :app:testDebugUnitTest`
