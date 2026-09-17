# Fix Layout Rendering and Configuration Issues

The layouts are not showing their proper interface due to several critical configuration errors in the project: a malformed `AndroidManifest.xml`, duplicate IDs in `activity_enter_queue.xml`, and missing dependencies required by the UI components.

## User Review Required

> [!IMPORTANT]
> I will be updating your `libs.versions.toml` and `app/build.gradle.kts` with the specific versions you provided. Please ensure these versions are compatible with your project's overall requirements.

## Proposed Changes

### Core Configuration

#### [MODIFY] [AndroidManifest.xml](file:///C:/Users/montl/AndroidStudioProjects/queue_quick/app/src/main/AndroidManifest.xml)
- Fix the malformed XML structure.
- Correctly close the `<application>` tag.
- Apply the base theme `Theme.QueueQuick` to the application.

#### [MODIFY] [libs.versions.toml](file:///C:/Users/montl/AndroidStudioProjects/queue_quick/gradle/libs.versions.toml)
- Add missing version references for `recyclerview`, `drawerlayout`, and `zxing`.
- Update `material` and `constraintlayout` to the requested versions.

#### [MODIFY] [build.gradle.kts (app)](file:///C:/Users/montl/AndroidStudioProjects/queue_quick/app/build.gradle.kts)
- Include the new dependencies in the `dependencies` block.
- Standardize the `compileSdk` configuration.

---

### UI Layouts

#### [MODIFY] [activity_enter_queue.xml](file:///C:/Users/montl/AndroidStudioProjects/queue_quick/app/src/main/res/layout/activity_enter_queue.xml)
- Remove the duplicate `EditText` with ID `@+id/etDepartment`.

## Verification Plan

### Automated Tests
- Run `./gradlew assembleDebug` to verify that the project builds correctly with the new dependencies and fixed XML files.

### Manual Verification
- Verify in the Android Studio Layout Editor that `activity_staff_home.xml`, `activity_view_queue.xml`, `activity_qrscanner.xml`, and `activity_enter_queue.xml` render correctly.
