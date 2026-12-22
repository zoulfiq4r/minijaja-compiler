![Java](https://img.shields.io/badge/Java-ED8B00?style=flat&logo=openjdk&logoColor=white)
![Maven](https://img.shields.io/badge/Maven-C71A36?style=flat&logo=apachemaven&logoColor=white)
![JavaFX](https://img.shields.io/badge/JavaFX-Workbench-blue?style=flat)
![Tests](https://img.shields.io/badge/Tests-284%20passing-brightgreen?style=flat)
![Coverage](https://img.shields.io/badge/JaCoCo-93.43%25-success?style=flat)
![CI](https://img.shields.io/badge/GitLab_CI-SonarQube-FC6D26?style=flat&logo=gitlab&logoColor=white)

# MiniJaja and JajaCode — Groupe 3

JavaFX workbench, AST interpreter, compiler, and stack-based virtual machine for **MiniJaja** and **JajaCode** (Master 1 Software & System Engineering, Université Marie et Louis Pasteur). It supports direct AST interpretation, compilation to JajaCode, breakpoint/step debugging, memory snapshots, and side-by-side equivalence verification.

**Team contribution:** This five-person project was developed collaboratively. We shared and rotated work across the compiler, interpreter/VM, JavaFX workbench, debugging, and tests rather than assigning fixed ownership by component.

## Visual Walkthrough

| Compile, Run & JajaCode Output | Execution Comparison (`ALL MATCH`) |
| :---: | :---: |
| ![Compile, run, and generated JajaCode](docs/workbench-run.png) | ![Side-by-side comparison between JajaCode VM and MiniJaja interpreter](docs/workbench-compare.png) |

## Architecture & Execution Equivalence

```mermaid
flowchart LR
    UI[JavaFX Workbench\nMiniJajaApp] --> WF[Document Workflow &\nMiniJajaService]
    WF --> PS[JavaCC/JJTree Parser &\nSemantic Checker]
    PS --> INT[MiniJaja Interpreter\nAST]
    PS --> CMP[MiniJaja Compiler] --> VM[JajaCode VM]
    INT --> EQ[ExecutionComparisonService]
    VM --> EQ
```

Both execution paths share the same quadruplet stack/scope model and heap representation, comparing output, stack, and heap at the end of `main` before cleanup.

## Prerequisites & Run

- JDK 25 and Maven
- On Linux runners, JavaFX also requires Pango and fontconfig (see `.gitlab-ci.yml`).

### PowerShell

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-25"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
mvn javafx:run
```

> Packaging note: The Maven Shade manifest still points to a placeholder `App` entry point rather than `MiniJajaApp`, so use `mvn javafx:run` to launch the workbench.

## Try a MiniJaja Program

```minijaja
class Sum {
    main {
        int i = 1;
        int total = 0;
        while (5 > i) {
            total += i;
            i++;
        };
        writeln(total);
    }
}
```

1. **F6** — Compile (combines non-empty tabs; uses the active file's `main` as entry point).
2. **F5** — Run compiled JajaCode; check Console for `10` and the numbered instructions.
3. **Ctrl+F5** — Inspect generated JajaCode.
4. **Ctrl+Shift+F5** — Compare direct interpretation vs. compiled VM execution on the active tab (`ALL MATCH` for Output, Stack, and Heap).

Any edit invalidates the current compiled artifact and debug session until recompiled. Diagnostics route to **Problems**, progress to **Build Log**, and outputs/snapshots to **Console**, **Memory**, and **Compare**.

## Debugging & Type Checking

- **Breakpoints & stepping:** Enter a 1-based JajaCode instruction number, click **Toggle Breakpoint**, then use **Debug**, **Step**, **Continue**, and **Stop Debug**.
- **Early type errors:** Changing `int total = 0;` to `int total = true;` reports a semantic diagnostic in **Problems** before code generation.

## Tests, Battery & Coverage

| Command | Purpose |
| :--- | :--- |
| `mvn test` | Run JUnit, Cucumber (BDD), and headless TestFX/Monocle tests |
| `mvn clean test -Pcoverage` | Generate JaCoCo report at `target/artifacts/coverage/index.html` |
| `mvn test -Dtest=MiniJajaBatteryTest -Dminijaja.strictBattery=true` | Verify output/error parity across the 6 course battery programs (`0.mjj`, `1.mjj`, `fact.mjj`, `quick_sort.mjj`, `synonymie.mjj`, `tas.mjj`) |

- **Latest reported suite:** 284 tests passing (0 failures, errors, or skips), including 7 Cucumber scenarios, 10 TestFX tests, and 51 parser grammar tests.
- **JaCoCo coverage:** 93.43% instructions / 83.30% branches on hand-written packages (81.73% / 72.12% across all classes including generated parser code).

## CI/CD & Quality Gates

- **GitLab CI (`.gitlab-ci.yml`):** Multi-stage Temurin/Maven 25 pipeline (build, test with JaCoCo, verify).
- **SonarQube (`sonar-project.properties`):** Imports JaCoCo coverage and blocks deployment when `SONAR_TOKEN` is set and the quality gate fails.
- **Nexus (`pom.xml`, `maven-settings.sh`):** Publishes snapshots from the default branch and release artifacts on `vX.Y.Z` tags when credentials are configured.

## Roadmap

- Direct AST interpreter stepping and source-line breakpoint mapping.
- Pointing the Shade manifest to `MiniJajaApp` and enforcing LF line endings in `.gitattributes`.
