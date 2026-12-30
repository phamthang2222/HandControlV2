# Android Development Agents - Rules & Skill Set

This document defines the official architecture standard, rules, and conventions for AI Agents and developers working on the **HandControlV2** project.

## 1. Core Architecture & Tech Stack
- **Architecture**: Strict MVVM (Model-View-ViewModel) + Clean Architecture.
- **Module Layout**: Single-module `:app`, `namespace` and `applicationId` = `com.phamthang.base`.
- **Language**: Kotlin 100%. Follow idiomatic Kotlin (immutability, data classes, extension functions). Zero Java source files in `app/src/main/java`.
- **Dependency Injection**: Hilt (`@HiltViewModel`, `@AndroidEntryPoint`, `@Inject`, `@Module`, `@InstallIn`).
- **Asynchronous / Stream**: Kotlin Coroutines & `StateFlow`/`SharedFlow`. **DO NOT** use `LiveData`, `RxJava`, `EventBus`, or Callbacks.
- **UI Framework**: XML with ViewBinding.

---

## 2. Package Structure & Dependency Boundaries

Official package tree under `com.phamthang.base`:

```text
com.phamthang.base
├── App.kt
├── core/
│   ├── ads/            # AdsHelper, NativeType
│   ├── base/           # BaseBindingActivity, BaseActivity, BaseBindingFragment, BaseFragment, BaseDialogFragment, BaseBottomSheetFragment, adapters
│   ├── di/             # RepositoryModule (@Binds), AppModule (@Provides)
│   ├── extension/      # Kotlin/Android extensions, collectLifecycleFlow
│   ├── network/        # NetworkReceiver
│   ├── ui/
│   │   ├── component/  # Reusable custom views (BottomViewNav, EllipsizeTextView, MovableText, LoadingView, etc.)
│   │   ├── dialog/     # Shared dialogs and bottom sheets (DialogPer, DialogDelete, DialogReward, PermissionBts)
│   │   └── rate/       # In-app rating helpers and RatingDialog
│   └── util/           # Constants, SystemUtil, PermissionManager, AboutApp
├── domain/             # Pure Kotlin contracts, models, and pragmatic use cases
│   ├── catalog/        # EffectCatalog, CatalogEffect: the effects on the server, and downloading them
│   ├── character/      # FingerCharacter, CharacterSet, CastMember, FingerSlot, CharacterRepository
│   ├── collection/     # MediaKind, CollectionRepository (saved photos and videos)
│   ├── effect/         # Effect, EffectRepository
│   ├── hand/           # CameraFrame, UprightImage, FrameConverter, HandDetector, BackgroundHandDetection, TrackHandsUseCase (gestures: HandsTracker, HandTracker),
│   │                   # TrackHandFrameUseCase (thumbs and index fingers: HandFrameFollower, PointFlow),
│   │                   # TrackFingersUseCase (all ten fingertips: FingersFollower), TrackingReport, MonotonicClock, DiagnosticLogger, models/filters
│   ├── preferences/    # AppPreferences
│   ├── sound/          # Sound, SoundRepository, SoundMixer
│   ├── template/       # TemplateKind
│   └── video/          # VideoStore
├── data/               # Concrete repository/store/preferences implementations
│   ├── character/      # CharacterRepositoryImpl, CharacterApi, DTOs. The list and the GIFs are kept for offline use
│   ├── catalog/        # EffectCatalogImpl, CatalogApi, DTOs. Files are kept by their SHA-256 in noBackupFilesDir
│   ├── collection/     # CollectionRepositoryImpl
│   ├── effect/         # EffectRepositoryImpl
│   ├── hand/           # MediaPipeHandDetector, SecondHandSearch
│   ├── network/        # RetryInterceptor: asks again after a short failure, and logs every request under the tag `Api` in debug builds
│   ├── local/          # AppPreferencesImpl
│   ├── sound/          # RawSoundRepository (the music in res/raw), Media3SoundMixer (puts it into a video)
│   └── video/          # VideoStoreImpl
├── engine/             # Real-time camera & Filament 3D rendering engines
│   ├── camera/         # CameraController, CameraViewController, ReopenPolicy
│   ├── sound/          # SoundPlayer: plays the music while recording
│   └── render/         # FilamentStage, EffectLayer, EffectOverlayFilter, CameraMeshQueue, GlbMaterials, meshes/loaders
│       ├── scene/      # Hand Tracking and Reverse Effects: Scene, SceneLayer, SceneFilter. Shaders come from the server; what they share is in assets/scenes
│       ├── character/  # Finger Character: CharacterLayer, CharacterStage (what to draw), HandEffects (what happens when a hand closes and opens, drawn by lot by HandShow), FingerTrail, CharacterSheet (GIF to texture), CharacterFilter
│       └── effect/     # EffectDirector, EffectDesign (lists every effect), EffectForm, EffectModel, EffectMath, PoseGlide. Each effect is a *Forms.kt file in the folder of its group:
│           ├── camera/    # What bends or darkens the camera image: CameraMesh, CameraLook, CameraDimmer, CameraPieces
│           ├── shared/    # What effects are built from: HeldForm, ChargedForm, Floaters, FingerSpin, LightBatch, Particles, Curve, ...
│           ├── element/   # Fire, Ice, Water, Lightning, Typhoon
│           ├── nature/    # Forest, Dandelion, Gem
│           ├── creature/  # Dragon, Phoenix, Butterfly
│           ├── cosmos/    # Star, Space, StarGate, MoonWave
│           ├── magic/     # Energy, MagicCircle, Sword, TwinOrb
│           ├── party/     # Heart, Firework, Halloween, GoldenGoat (Lunar New Year, with Firecracker)
│           ├── tech/      # Cyber, Arcade, NeonCut, PrismBeam
│           ├── illusion/  # TimeTwist, BrokenGlass, Puzzle, FreezeFrame
│           └── art/       # Music, InkBloom, SilkDance
└── presentation/       # Activities, Fragments, Adapters, UiStates, ViewModels
    ├── default_ui/     # splash, language, no_internet, permission, setting, tutorial, welcome_back
    ├── home/           # HomeActivity, HomeVM, HomeUiState, home/, collection/, settings/
    ├── feature/        # Shared by the list screens: FeatureAdapter, ListUiState
    ├── effect/         # Effect Control: EffectListActivity, names and pictures of the effects
    ├── template/       # Hand Tracking and Reverse Effects: list and preview
    ├── character/      # Finger Character: list and AddCharacterActivity
    ├── camera/         # CaptureActivity/CaptureVM (shared), CameraActivity (Effect Control),
    │                   # SceneCameraActivity (Hand Tracking, Reverse Effects),
    │                   # CharacterCameraActivity (Finger Character), CaptureResultActivity
    └── player/         # PlayerActivity: photo and video viewer
```

### Strict Unidirectional Dependency Rules
- `presentation/` -> `domain/`, `engine/`, `core/` (**NEVER** `data/`).
- `data/` -> `domain/` (bind implementations via `@Binds` in `core/di/RepositoryModule`). **NEVER** `presentation/` or `engine/`.
- `engine/` -> `domain/` only (+ Android/CameraView/Filament SDKs). **NEVER** `data/`, `presentation/`, or `core/`.
- `domain/` -> 100% Pure Kotlin (**ZERO** `android.*`, `androidx.*`, `dagger.*`, `com.phamthang.base.core.*`, `com.phamthang.base.data.*`, `com.phamthang.base.engine.*`, `com.phamthang.base.presentation.*`). `javax.inject.Inject` is allowed.

---

## 3. ViewModel & State Management Guidelines (UDF)
- **Screens without ViewModel**: Extend `BaseBindingActivity<VB>` or `BaseBindingFragment<VB>` directly. **DO NOT** create empty ViewModels or `CommonVM`.
- **Hilt Entry Points**: Every concrete Activity extending `BaseBindingActivity` or `BaseActivity` MUST be annotated with `@AndroidEntryPoint` (so Hilt injects `appPreferences: AppPreferences`). Do NOT annotate abstract generic base classes with `@AndroidEntryPoint`.
- **Screens with State / Logic**: Extend `BaseActivity<VM, VB>` or `BaseFragment<VM, VB>` with a `@HiltViewModel` injecting dependencies via constructor `@Inject`.
- State management strictly follows **Unidirectional Data Flow (UDF)**:
  - Expose UI State as a single `StateFlow<UiState>` (using `.asStateFlow()`).
  - Keep mutable state private (`private val _uiState = MutableStateFlow(...)`).
  - Represent UI and recording states using `sealed interface` (or `sealed class`, e.g., `Idle`, `Loading`, `Success`, `Error`) and immutable data classes.
  - Collect flows in Activities/Fragments using `collectLifecycleFlow`.
- Handle Coroutines using `viewModelScope.launch` and appropriate Dispatchers (`Dispatchers.IO` for background, `Dispatchers.Main` for UI).
- **Pragmatic UseCases**: Only create UseCases when there is real coordination logic (e.g., `TrackHandsUseCase`, injecting `MonotonicClock` and `DiagnosticLogger` so frame tracking stays pure Kotlin and unit-testable).

---

## 4. Real-Time Camera & 3D Render Boundaries
- Keep camera capture and Filament 3D rendering isolated inside `engine/camera/` and `engine/render/`.
- Keep high-frequency frame/pose streams (e.g., `TrackHandsUseCase.hands: StateFlow<List<HandPose?>>`) separate from low-frequency `UiState` so UI updates are never spammed by per-frame emissions.
- Never do slow work in the camera's frame callback: frames that wait there make the hands trail behind. Detection runs in `BackgroundHandDetection`, and `HandFrameFollower` and `FingersFollower` move the fingertips on with every frame in between.
- `TrackingReport` logs the speed of every step, and every failure of the hand detection, under the tag `HandPerf` in debug builds. It is not scoped, so take it from `BackgroundHandDetection.report` instead of injecting another one.
- Always release GL/Filament and native detector resources (e.g., `stage.destroy()`, `handTracking.close()`) in `onDestroy()`.

---

## 5. Data & Dependency Injection Rules
- Repository, store, and preferences `interface` contracts live in `domain/`; concrete implementations live in `data/`.
- Bind implementations using `@Binds` in `core/di/RepositoryModule.kt` (`SingletonComponent`), and provide framework singletons (such as `MonotonicClock` and `DiagnosticLogger`) in `core/di/AppModule.kt` (`@Provides`).
- Keep per-screen stateful native/detector resources unscoped (e.g., `HandDetector` is NOT `@Singleton` so each camera screen loads and closes its own model).
- Always wrap fallible I/O, API, Database, or detector operations in Kotlin `Result<T>` to safely catch and handle exceptions.
- Never expose raw DTOs / platform entities directly to the UI layer; map them to Domain models first.
- Preserve existing `SharedPreferences` file names (`SharePrefConfigApp`, `effects`, `MY_PRE`) and key strings to maintain compatibility with persisted user data.

---

## 6. Coding Standards & Testing
- **Null Safety**: Strictly avoid non-null assertions (`!!`). Use safe calls (`?.`), Elvis operator (`?:`), `let`, or `checkNotNull(...)` with clear messages.
- **Kotlin 100%**: Zero `.java` source files in `app/src/main/java`.
- **String Resources**: Do not hardcode user-facing strings in UI/XML. Always use `@string/...` or Context string resources.
- **Code Style**: Keep functions concise and single-responsibility. Follow official Kotlin Coding Conventions.
- **Unit Testing**:
  - Write testable code without static calls or direct object instantiations inside ViewModels or UseCases.
  - Use `JUnit4`, `MockK` for mocking, `Turbine` for testing `Flow` / `StateFlow`, and `kotlinx-coroutines-test`.
  - Keep `ArchitectureTest` passing — it enforces layer import boundaries, zero `LiveData`/`EventBus`, zero `!!`, and 100% Kotlin under `app/src/main/java/com/phamthang/base`.
- **Verification**: Verify changes with `./gradlew testDebugUnitTest assembleDebug`.

---

## 7. Specialized Agent Skill Files
- **Ads Integration (`AGENT_ADS.md`)**: Whenever the task involves integrating ads, reading an Ads Google Sheet, updating `AdsKey` / `RemoteKeys`, or using `AdsHelper`, you MUST read and follow `AGENT_ADS.md`.
- **Figma to Android XML UI (`AGENT_FIGMA_UI.md`)**: Whenever the task involves building or updating Android XML layouts, drawables, colors, or assets from a Figma URL/design, you MUST read and follow `AGENT_FIGMA_UI.md`.
