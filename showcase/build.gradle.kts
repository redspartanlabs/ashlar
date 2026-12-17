plugins {
    java
    id("org.springframework.boot") version "4.0.8"
    id("io.spring.dependency-management") version "1.1.7"
    id("gg.jte.gradle") version "3.2.4"
}

description = "Ashlar showcase - a demo application that consumes Ashlar as a dependency"

// NOTE for anyone editing the comments in this file: Kotlin block comments
// NEST. Writing a glob such as ashlar-slash-star-star inside a block comment
// opens a nested comment, and the closing marker then only closes that inner
// one - silently commenting out the remainder of the build script with no
// error reported. Prefer line comments when prose needs to contain globs.

// Resolvable view of the Ashlar artifact, used to read templates OUT of the
// jar rather than off the sibling project's source tree. That distinction is
// the whole point of the exercise: reaching into ../ashlar/src/main/jte would
// "work" here and prove nothing about an external consumer.
val ashlarArtifact = configurations.create("ashlarArtifact") {
    isCanBeConsumed = false
    isCanBeResolved = true
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("gg.jte:jte-spring-boot-starter-4:3.2.4")

    // Ashlar as an ordinary dependency. Swapping this line for
    // implementation("dev.redspartan:ashlar:0.1.0") is the only change an
    // external consumer would make - everything below is what that consumer's
    // build has to do as well, and is the thing being validated.
    implementation(project(":ashlar"))
    ashlarArtifact(project(":ashlar"))

    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// JTE's Gradle plugin takes exactly one sourceDirectory, and it must be a real
// directory on disk. A consumer therefore cannot simply point it at
// src/main/jte and expect Ashlar's templates - shipped inside a jar - to be
// visible alongside their own.
//
// So the build stages one merged JTE source root: this application's own
// templates, plus Ashlar's templates unpacked from the artifact. Filtering on
// the "ashlar" prefix preserves the namespace - Ashlar's files are already
// laid out as ashlar/components/button.jte inside the jar, so unpacking them
// here yields build/jte-sources/ashlar/components/button.jte and makes
// @template.ashlar.components.button(...) resolve.
//
// Staging into build/ rather than extracting into src/main/jte is deliberate:
// a library has no business writing into a consumer's source tree, where the
// files would be easy to edit by mistake and easy to commit by accident.
val jteSourceRoot = layout.buildDirectory.dir("jte-sources")

val assembleJteSources = tasks.register<Sync>("assembleJteSources") {
    description = "Merges this application's templates with Ashlar's, extracted from the artifact."
    group = "build"

    into(jteSourceRoot)

    // `elements` (rather than `files`) carries the producing task dependency,
    // so Gradle knows this task must run after :ashlar:jar on a clean build.
    from(ashlarArtifact.elements.map { locations -> locations.map { zipTree(it.asFile) } }) {
        include("ashlar/**")
    }

    from("src/main/jte")
}

jte {
    generate()
    sourceDirectory.set(jteSourceRoot.get().asFile.toPath())
}

tasks.named("generateJte") {
    dependsOn(assembleJteSources)
}

// Ashlar's stylesheet is a jar RESOURCE (META-INF/resources/ashlar/css), not part
// of the ashlar/** template namespace staged above, so it gets its own staging
// step: extracted from the artifact, flattened to a single file the Tailwind
// entry can @import with a plain relative path.
val ashlarCssStage = layout.buildDirectory.dir("ashlar-css")

val stageAshlarCss = tasks.register<Sync>("stageAshlarCss") {
    description = "Extracts ashlar.css from the Ashlar artifact for the Tailwind build to import."
    group = "build"

    into(ashlarCssStage)
    from(ashlarArtifact.elements.map { locations -> locations.map { zipTree(it.asFile) } }) {
        include("META-INF/resources/ashlar/css/ashlar.css")
        eachFile { relativePath = RelativePath(true, name) }
        includeEmptyDirs = false
    }
}

// Tailwind scans the same staged directory, which is how Ashlar's utility
// classes survive content scanning: the templates Tailwind needs to see are
// the extracted ones, not anything in this application's own source tree.
val buildCss = tasks.register<Exec>("buildCss") {
    description = "Compiles Tailwind CSS, scanning both this app's and Ashlar's staged templates."
    group = "build"

    dependsOn(assembleJteSources, stageAshlarCss)

    workingDir = rootDir
    val npm = if (System.getProperty("os.name").lowercase().contains("windows")) "npm.cmd" else "npm"
    commandLine(npm, "run", "build:css")

    inputs.dir(jteSourceRoot)
    inputs.dir(ashlarCssStage)
    inputs.dir("src/main/tailwind")
    outputs.file("src/main/resources/static/css/app.css")
}

tasks.named("processResources") {
    dependsOn(buildCss)
}

// V1 cascade verification (test-only). Compiles the Path A wrapper entry
// points under src/test/tailwind with the real Tailwind CLI, against the same
// staged templates the production stylesheet is built from. The outputs live
// under build/ and are served to a real browser by the cascade tests; nothing
// here feeds the production app.css.
val cascadeCssDir = layout.buildDirectory.dir("generated/cascade-css")

fun registerCascadeCss(taskName: String, entry: String, outputName: String) = tasks.register<Exec>(taskName) {
    description = "Compiles $entry with the real Tailwind CLI for the cascade tests."
    group = "verification"

    dependsOn(assembleJteSources)

    workingDir = rootDir
    val npmCommand = if (System.getProperty("os.name").lowercase().contains("windows")) "npm.cmd" else "npm"
    val output = cascadeCssDir.map { it.file(outputName) }

    inputs.file(entry)
    inputs.dir("src/test/tailwind")
    inputs.dir("src/test/resources/cascade")
    inputs.dir("src/test/resources/parity")
    inputs.dir("src/main/tailwind")
    inputs.dir(jteSourceRoot)
    outputs.file(output)

    doFirst {
        output.get().asFile.parentFile.mkdirs()
    }
    commandLine(
        npmCommand, "exec", "--no", "--", "tailwindcss",
        "-i", file(entry).absolutePath,
        "-o", output.get().asFile.absolutePath,
        "--minify"
    )
}

val buildCascadePathA = registerCascadeCss("buildCascadePathA", "src/test/tailwind/path-a-entry.css", "path-a.css")
val buildCascadePathAWrongOrder = registerCascadeCss("buildCascadePathAWrongOrder", "src/test/tailwind/path-a-wrong-order-entry.css", "path-a-wrong-order.css")

// Phase A entries: (task name, entry file, output name).
val phaseACascadeEntries = listOf(
    Triple("buildCascadeA2Import", "src/test/tailwind/a2-import-entry.css", "a2-import.css"),
    Triple("buildCascadeA2ImportNoStatement", "src/test/tailwind/a2-import-no-statement-entry.css", "a2-import-no-statement.css"),
    Triple("buildCascadeA2ImportAshFirst", "src/test/tailwind/a2-import-ash-first-entry.css", "a2-import-ash-first.css"),
    Triple("buildCascadeA3PropertiesFirst", "src/test/tailwind/a3-properties-first-entry.css", "a3-properties-first.css"),
    Triple("buildCascadeA4AppLayerLast", "src/test/tailwind/a4-app-layer-last-entry.css", "a4-app-layer-last.css"),
    Triple("buildCascadePhaseCBaseline", "src/test/tailwind/phase-c-baseline-entry.css", "phase-c-baseline.css"),
    Triple("buildCascadeBadgeOracle", "src/test/tailwind/badge-oracle-entry.css", "badge-oracle.css"),
    Triple("buildCascadeBadgeLegacyScoped", "src/test/tailwind/badge-legacy-scoped-entry.css", "badge-legacy-scoped.css"),
    Triple("buildCascadeAlertOracle", "src/test/tailwind/alert-oracle-entry.css", "alert-oracle.css"),
    Triple("buildCascadeAlertLegacyScoped", "src/test/tailwind/alert-legacy-scoped-entry.css", "alert-legacy-scoped.css"),
    Triple("buildCascadeDividerOracle", "src/test/tailwind/divider-oracle-entry.css", "divider-oracle.css"),
    Triple("buildCascadeDividerLegacyScoped", "src/test/tailwind/divider-legacy-scoped-entry.css", "divider-legacy-scoped.css"),
    Triple("buildCascadeProgressOracle", "src/test/tailwind/progress-oracle-entry.css", "progress-oracle.css"),
    Triple("buildCascadeProgressLegacyScoped", "src/test/tailwind/progress-legacy-scoped-entry.css", "progress-legacy-scoped.css"),
    Triple("buildCascadeEmptyStateOracle", "src/test/tailwind/empty-state-oracle-entry.css", "empty-state-oracle.css"),
    Triple("buildCascadeEmptyStateLegacyScoped", "src/test/tailwind/empty-state-legacy-scoped-entry.css", "empty-state-legacy-scoped.css"),
    Triple("buildCascadeIconOracle", "src/test/tailwind/icon-oracle-entry.css", "icon-oracle.css"),
    Triple("buildCascadeIconLegacyScoped", "src/test/tailwind/icon-legacy-scoped-entry.css", "icon-legacy-scoped.css"),
    Triple("buildCascadeSpinnerOracle", "src/test/tailwind/spinner-oracle-entry.css", "spinner-oracle.css"),
    Triple("buildCascadeSpinnerLegacyScoped", "src/test/tailwind/spinner-legacy-scoped-entry.css", "spinner-legacy-scoped.css"),
    Triple("buildCascadeSkeletonOracle", "src/test/tailwind/skeleton-oracle-entry.css", "skeleton-oracle.css"),
    Triple("buildCascadeSkeletonLegacyScoped", "src/test/tailwind/skeleton-legacy-scoped-entry.css", "skeleton-legacy-scoped.css"),
    Triple("buildCascadeListOracle", "src/test/tailwind/list-oracle-entry.css", "list-oracle.css"),
    Triple("buildCascadeListLegacyScoped", "src/test/tailwind/list-legacy-scoped-entry.css", "list-legacy-scoped.css"),
    Triple("buildCascadeTimelineOracle", "src/test/tailwind/timeline-oracle-entry.css", "timeline-oracle.css"),
    Triple("buildCascadeTimelineLegacyScoped", "src/test/tailwind/timeline-legacy-scoped-entry.css", "timeline-legacy-scoped.css"),
    Triple("buildCascadeStepperOracle", "src/test/tailwind/stepper-oracle-entry.css", "stepper-oracle.css"),
    Triple("buildCascadeStepperLegacyScoped", "src/test/tailwind/stepper-legacy-scoped-entry.css", "stepper-legacy-scoped.css"),
    Triple("buildCascadeBreadcrumbsOracle", "src/test/tailwind/breadcrumbs-oracle-entry.css", "breadcrumbs-oracle.css"),
    Triple("buildCascadeBreadcrumbsLegacyScoped", "src/test/tailwind/breadcrumbs-legacy-scoped-entry.css", "breadcrumbs-legacy-scoped.css"),
    Triple("buildCascadePaginationOracle", "src/test/tailwind/pagination-oracle-entry.css", "pagination-oracle.css"),
    Triple("buildCascadePaginationLegacyScoped", "src/test/tailwind/pagination-legacy-scoped-entry.css", "pagination-legacy-scoped.css"),
    Triple("buildCascadeLayoutUtilitiesOracle", "src/test/tailwind/layout-utilities-oracle-entry.css", "layout-utilities-oracle.css"),
    Triple("buildCascadeLayoutUtilitiesLegacyScoped", "src/test/tailwind/layout-utilities-legacy-scoped-entry.css", "layout-utilities-legacy-scoped.css"),
    Triple("buildCascadePageCompositionOracle", "src/test/tailwind/page-composition-oracle-entry.css", "page-composition-oracle.css"),
    Triple("buildCascadePageCompositionLegacyScoped", "src/test/tailwind/page-composition-legacy-scoped-entry.css", "page-composition-legacy-scoped.css"),
    Triple("buildCascadeCardOracle", "src/test/tailwind/card-oracle-entry.css", "card-oracle.css"),
    Triple("buildCascadeCardLegacyScoped", "src/test/tailwind/card-legacy-scoped-entry.css", "card-legacy-scoped.css"),
    Triple("buildCascadeButtonOracle", "src/test/tailwind/button-oracle-entry.css", "button-oracle.css"),
    Triple("buildCascadeButtonLegacyScoped", "src/test/tailwind/button-legacy-scoped-entry.css", "button-legacy-scoped.css"),
    Triple("buildCascadeNavigationOracle", "src/test/tailwind/navigation-oracle-entry.css", "navigation-oracle.css"),
    Triple("buildCascadeNavigationLegacyScoped", "src/test/tailwind/navigation-legacy-scoped-entry.css", "navigation-legacy-scoped.css"),
    Triple("buildCascadeTabsOracle", "src/test/tailwind/tabs-oracle-entry.css", "tabs-oracle.css"),
    Triple("buildCascadeTabsLegacyScoped", "src/test/tailwind/tabs-legacy-scoped-entry.css", "tabs-legacy-scoped.css"),
    Triple("buildCascadeAccordionOracle", "src/test/tailwind/accordion-oracle-entry.css", "accordion-oracle.css"),
    Triple("buildCascadeAccordionLegacyScoped", "src/test/tailwind/accordion-legacy-scoped-entry.css", "accordion-legacy-scoped.css"),
    Triple("buildCascadeTreeOracle", "src/test/tailwind/tree-oracle-entry.css", "tree-oracle.css"),
    Triple("buildCascadeTreeLegacyScoped", "src/test/tailwind/tree-legacy-scoped-entry.css", "tree-legacy-scoped.css"),
    Triple("buildCascadeTextEntryOracle", "src/test/tailwind/text-entry-oracle-entry.css", "text-entry-oracle.css"),
    Triple("buildCascadeTextEntryLegacyScoped", "src/test/tailwind/text-entry-legacy-scoped-entry.css", "text-entry-legacy-scoped.css"),
    Triple("buildCascadeChoiceOracle", "src/test/tailwind/choice-oracle-entry.css", "choice-oracle.css"),
    Triple("buildCascadeChoiceLegacyScoped", "src/test/tailwind/choice-legacy-scoped-entry.css", "choice-legacy-scoped.css"),
    Triple("buildCascadeToggleOracle", "src/test/tailwind/toggle-oracle-entry.css", "toggle-oracle.css"),
    Triple("buildCascadeToggleLegacyScoped", "src/test/tailwind/toggle-legacy-scoped-entry.css", "toggle-legacy-scoped.css"),
    Triple("buildCascadeFileUploadOracle", "src/test/tailwind/file-upload-oracle-entry.css", "file-upload-oracle.css"),
    Triple("buildCascadeFileUploadLegacyScoped", "src/test/tailwind/file-upload-legacy-scoped-entry.css", "file-upload-legacy-scoped.css"),
    Triple("buildCascadeTableOracle", "src/test/tailwind/table-oracle-entry.css", "table-oracle.css"),
    Triple("buildCascadeTableLegacyScoped", "src/test/tailwind/table-legacy-scoped-entry.css", "table-legacy-scoped.css"),
    Triple("buildCascadeFacetOracle", "src/test/tailwind/facet-oracle-entry.css", "facet-oracle.css"),
    Triple("buildCascadeFacetLegacyScoped", "src/test/tailwind/facet-legacy-scoped-entry.css", "facet-legacy-scoped.css"),
    Triple("buildCascadeOverlayOracle", "src/test/tailwind/overlay-oracle-entry.css", "overlay-oracle.css"),
    Triple("buildCascadeOverlayLegacyScoped", "src/test/tailwind/overlay-legacy-scoped-entry.css", "overlay-legacy-scoped.css"),
    Triple("buildCascadeFloatingOracle", "src/test/tailwind/floating-oracle-entry.css", "floating-oracle.css"),
    Triple("buildCascadeFloatingLegacyScoped", "src/test/tailwind/floating-legacy-scoped-entry.css", "floating-legacy-scoped.css"),
    Triple("buildCascadeDropdownMenuOracle", "src/test/tailwind/dropdown-menu-oracle-entry.css", "dropdown-menu-oracle.css"),
    Triple("buildCascadeDropdownMenuLegacyScoped", "src/test/tailwind/dropdown-menu-legacy-scoped-entry.css", "dropdown-menu-legacy-scoped.css"),
    Triple("buildCascadeThemeToggleOracle", "src/test/tailwind/theme-toggle-oracle-entry.css", "theme-toggle-oracle.css"),
    Triple("buildCascadeThemeToggleLegacyScoped", "src/test/tailwind/theme-toggle-legacy-scoped-entry.css", "theme-toggle-legacy-scoped.css"),
    Triple("buildCascadeToastOracle", "src/test/tailwind/toast-oracle-entry.css", "toast-oracle.css"),
    Triple("buildCascadeToastLegacyScoped", "src/test/tailwind/toast-legacy-scoped-entry.css", "toast-legacy-scoped.css"),
    Triple("buildCascadeComboboxOracle", "src/test/tailwind/combobox-oracle-entry.css", "combobox-oracle.css"),
    Triple("buildCascadeSelectOracle", "src/test/tailwind/select-oracle-entry.css", "select-oracle.css"),
    Triple("buildCascadeComboboxLegacyScoped", "src/test/tailwind/combobox-legacy-scoped-entry.css", "combobox-legacy-scoped.css"),
    Triple("buildCascadeSelectLegacyScoped", "src/test/tailwind/select-legacy-scoped-entry.css", "select-legacy-scoped.css"),
    Triple("buildCascadeDatePickerOracle", "src/test/tailwind/date-picker-oracle-entry.css", "date-picker-oracle.css"),
    Triple("buildCascadeDatePickerLegacyScoped", "src/test/tailwind/date-picker-legacy-scoped-entry.css", "date-picker-legacy-scoped.css"),
    Triple("buildCascadeDateRangePickerOracle", "src/test/tailwind/date-range-picker-oracle-entry.css", "date-range-picker-oracle.css"),
    Triple("buildCascadeDateRangePickerLegacyScoped", "src/test/tailwind/date-range-picker-legacy-scoped-entry.css", "date-range-picker-legacy-scoped.css"),
    Triple("buildCascadeFilterBarOracle", "src/test/tailwind/filter-bar-oracle-entry.css", "filter-bar-oracle.css"),
    Triple("buildCascadeFilterBarLegacyScoped", "src/test/tailwind/filter-bar-legacy-scoped-entry.css", "filter-bar-legacy-scoped.css")
).map { (taskName, entry, outputName) -> registerCascadeCss(taskName, entry, outputName) }

val buildCascadeCss = tasks.register("buildCascadeCss") {
    description = "Builds every Path A stylesheet used by the cascade tests."
    group = "verification"
    dependsOn(buildCascadePathA, buildCascadePathAWrongOrder)
    dependsOn(phaseACascadeEntries)
}

tasks.named<Test>("test") {
    dependsOn(buildCascadeCss)
    systemProperty("ashlar.cascade.dir", cascadeCssDir.get().asFile.absolutePath)

    // Phase C runs the REAL packaged application and compares it with the generated
    // stylesheet: it needs the boot jar and the library's generated output.
    dependsOn(tasks.named("bootJar"))
    systemProperty("ashlar.showcase.jar", tasks.named<Jar>("bootJar").get().archiveFile.get().asFile.absolutePath)
    systemProperty("ashlar.css.generated", rootProject.layout.projectDirectory
        .file("ashlar/build/generated/css/META-INF/resources/ashlar/css/ashlar.css").asFile.absolutePath)
    dependsOn(":ashlar:generateAshlarCss")

    // Failure diagnostics: print the full exception, with its message, for a FAILED test only. Without this the CI log shows just the exception class and line, and
    // the parity suites' assertion messages (which name the differing step and fields) live only in a report CI does not upload. Passing tests stay silent.
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        showCauses = true
        showExceptions = true
        showStackTraces = false
    }
}
