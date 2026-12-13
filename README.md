# GODFORGED

Fabric mod source project for Minecraft Java 1.21.11.

## Build a JAR with GitHub Actions

1. Add the complete Fabric project files to this repository. The project may be placed directly in the repository root, or inside a folder named `godforged/`.
2. Open the **Actions** tab.
3. Select **Build GODFORGED** and choose **Run workflow** (or push a commit to `main`).
4. Wait for the build job to finish.
5. Open the successful workflow run and download the artifact named **GODFORGED-Minecraft-1.21.11**.

The artifact contains the remapped mod JAR. Do not use the `*-sources.jar` file.

## Build requirements

- Java 21
- Gradle 9.2.0 (the workflow installs this automatically)
- Minecraft 1.21.11
- Fabric Loom / Fabric Loader and Fabric API versions declared in `gradle.properties`

## Local build

From the directory containing `build.gradle`, run:

```bash
gradle clean build --no-daemon
```

The output is in `build/libs/`. Use the remapped JAR, not the sources JAR.

## Important

A successful Gradle build confirms that the source compiles and packages. It does not by itself confirm that every ability works correctly in-game or on a multiplayer server. Test the resulting JAR with the matching Minecraft, Fabric Loader, and Fabric API versions.
