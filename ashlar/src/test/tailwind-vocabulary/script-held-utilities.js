// TEST-ONLY FIXTURE for the Tailwind vocabulary extraction (ashlar/build.gradle.kts,
// generateTailwindVocabularyFixture). It is scanned, never run and never published.
// These stand for classes a script writes at run time and no template holds.
// Keep quote characters out of these comments: the extraction would read them as strings.

button.className = "ring-sky-400 hover:bg-sky-50";
button.classList.add('fixture-single:ring-sky-400');

// The negative control: this class-like word stands in no string, so it must not come out:
// fixture-outside-a-string:bg-sky-50
