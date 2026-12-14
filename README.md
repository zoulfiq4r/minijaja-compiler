# Groupe 3

## Run the tests

Use JDK 25 and Maven. The Linux runner needs the Pango and font packages installed
by the [GitLab configuration](.gitlab-ci.yml). Surefire uses Monocle and
software rendering for the JavaFX tests.


| Suite | Command |
| --- | --- |
| Full suite and coverage | `mvn -B clean test -Pcoverage` |
| Workbench smoke test | `mvn -B -Dtest=MiniJajaAppTestFX -Dgroups=smoke test` |
| Workbench acceptance and UI | `mvn -B -Dtest=MiniJajaCucumberSuite,MiniJajaAppTestFX test` |
| Both batteries with known-failure tracking | `mvn -B -Dtest=MiniJajaBatteryTest test` |
| Strict results against the expected outcomes | `mvn -B -Dtest=MiniJajaBatteryTest -Dminijaja.strictBattery=true test` |
| Supplied battery only, strict | `mvn -B '-Dtest=MiniJajaBatteryTest#suppliedPrograms' -Dminijaja.strictBattery=true test` |

Surefire writes JUnit XML to `target/surefire-reports/`. JaCoCo writes
`target/artifacts/coverage/index.html` and `target/artifacts/coverage/jacoco.xml`.
Run the full suite last to keep the Surefire directory aligned with the full
coverage run.

## 1. Module suites and rationales

JUnit unit tests check component contracts with exact values, state changes,
and exception types. Integration tests run small sources through the actual
parser, compiler, and runtimes. Parameterized tests cover equivalent input
classes and boundary values. The test trace below identifies the observable
behavior each suite verifies.

| Module | Suite and behavior traced | Rationale |
| --- | --- | --- |
| Grammar and AST | `AppTest` verifies expression parsing and evaluation. `MiniJajaAstTest` asserts declaration order, identifier values, types, empty AST lists, and rejected node types. | AST shape determines which nodes downstream visitors process. |
| Semantic checker | `TypedDeclTest`, `MiniJajaCompilerTest`, and battery cases BAT-10 to BAT-13 check declarations, definite assignment, argument validation, and constant reassignment. | Invalid programs should fail at semantic checking with the relevant diagnostic. |
| Memory and heap | `MemoryContractTest`, `QuadrupletTest`, `MemoryArrayTest`, `MemoryMethodTest`, `HeapTest`, and `MemorySnapshotTest` cover stack order and indexing, typed access, scope cleanup, heap bounds, collection, and snapshots. | An invalid write or scope transition can corrupt state that later instructions depend on. |
| Direct interpreter | `MiniJajaLanguageTest`, `LanguageParityTest`, and the battery exercise branch outcomes, zero and multiple loop iterations, recursion, arrays and runtime errors. | Complete programs exercise visitor behavior, output order, and shared runtime defects. |
| Compiler and JajaCode VM | `MiniJajaCompilerTest` and `JajaCodeInterpreterTest` verify jump targets, operand validation, stack underflow, isolated instruction effects, debug snapshots and result contracts. `LanguageParityTest` and the battery check exact output in both modes. | Instruction assertions locate translation defects. Independent expected outputs also detect mistakes shared by both runtimes. |
| Workbench workflow and file service | `MiniJajaDocumentWorkflowTest` and `MiniJajaServiceTest` check per-document artifact lifetime, file I/O, failure routing and debugger state. | Tests can identify storage and state errors at the action that causes them. |
| Editor and UI | `MiniJajaHighlighterTest` checks token styling and comment state after an edit. `MiniJajaAppTestFX` checks the real workbench controls and user-visible outcomes. | Syntax styling and UI wiring require observable assertions at the editor and control levels. |

### Coverage and CI verification

Baseline commit `15205a9` on `main`. Both runs used Maven 3.9.12 and
OpenJDK 25.0.5.1 on Linux ARM64. The baseline passed all 158 tests. The
implementation run recorded **220** cases, with **217** passing,
zero failures or errors, and three known discrepancies tracked as skipped in the
normal suite. The strict run below records those three as failures.

| Scope | Methods, before → after | Lines, before → after | Branches, before → after |
| --- | --- | --- | --- |
| All classes | 69.4% (704/1014) → 77.0% (783/1017) | 70.3% (3466/4930) → 76.8% (3837/4996) | 59.1% (1347/2281) → 66.3% (1542/2327) |
| Hand-written packages | 77.6% (437/563) → 90.2% (509/564) | 81.5% (1926/2363) → 92.3% (2186/2369) | 68.5% (734/1072) → 79.9% (857/1072) |
| Parser (generated) | 59.2% (267/451) → 60.5% (274/453) | 60.0% (1540/2567) → 62.8% (1651/2627) | 50.7% (613/1209) → 54.6% (685/1255) |
| AST helpers | 100.0% (7/7) → 100.0% (7/7) | 80.0% (16/20) → 90.0% (18/20) | 80.0% (24/30) → 86.7% (26/30) |
| Semantic checker | 84.5% (71/84) → 84.5% (71/84) | 92.4% (267/289) → 93.1% (269/289) | 79.5% (124/156) → 82.1% (128/156) |
| Memory, heap, and exceptions | 58.5% (79/135) → 99.3% (134/135) | 60.3% (272/451) → 95.8% (432/451) | 48.3% (112/232) → 84.5% (196/232) |
| Direct interpreter | 80.0% (52/65) → 80.0% (52/65) | 79.5% (182/229) → 79.5% (182/229) | 75.8% (91/120) → 76.7% (92/120) |
| Compiler, VM, and comparison | 90.5% (124/137) → 92.0% (126/137) | 93.1% (512/550) → 95.3% (524/550) | 81.3% (187/230) → 85.2% (196/230) |
| Workbench and editor | 78.2% (104/133) → 88.8% (119/134) | 82.5% (677/821) → 92.0% (761/827) | 64.5% (196/304) → 72.0% (219/304) |
| Legacy entry point | 0.0% (0/2) → 0.0% (0/2) | 0.0% (0/3) → 0.0% (0/3) | — → — |

The raw report includes generated JavaCC classes. The hand-written subtotal
omits the generated `parser` package for comparison only. The coverage and
SonarQube configurations keep their existing source scope. JaCoCo counts
constructors and synthetic methods. The HTML report lists missed methods
by class. The missing methods include workbench About and window-close
actions, visitor overloads such as `visit(ASTparseClasse, ...)`, and the
legacy `App.main` launcher. The 90.2% subtotal leaves 55 JaCoCo method
entries unexecuted. That count includes synthetic and fallback entries, and
the report does not establish that each is reachable from the workbench.

GitLab now publishes Surefire XML and JaCoCo artifacts and runs the scanner
in the same job that compiled and tested the project. The job checks for
the JaCoCo XML and compiled classes before scanning. When `SONAR_TOKEN`
is available, the scanner imports the XML and waits for the quality gate.
The YAML and shell syntax and local report generation were verified. A
token-enabled GitLab run is still needed to verify the server import and
quality gate. [SonarScanner for Maven documentation](https://docs.sonarsource.com/sonarqube-server/analyzing-source-code/scanners/sonarscanner-for-maven)

## 2. Acceptance suites and rationales

The [Cucumber scenarios](src/test/resources/features/workbench_workflow.feature)
exercise document workflows. TestFX exercises the actual workbench controls.
File tests inject the selected path at the native chooser boundary and use
real temporary files. This lets the headless suite verify the application
actions and filesystem effects. The desktop file-picker dialog itself is
outside this automated run.

| Requirement | Acceptance evidence | Expected behavior and rationale | Result |
| --- | --- | --- | --- |
| AC-01 Launch, compile, run, and inspect | Cucumber compile and inspect scenarios; TestFX smoke test | The startup program compiles, prints `Hello World!`, and shows JajaCode. Checks the main workbench flow. | Pass |
| AC-02 Show useful errors | Cucumber run-before-compile, expression, and runtime-failure scenarios; TestFX error checks | Syntax and runtime failures go to Problems, and expression mode gives a diagnostic for full programs. Checks visible recovery guidance. | Pass |
| AC-03 Invalidate edited programs | Cucumber edit and failed-compile scenario; TestFX `editingRequiresRecompilationBeforeTheToolbarCanRun` | Run requests recompilation after an edit, then shows the new output after compiling. Prevents stale execution. | Pass |
| AC-04 Isolate documents | Cucumber document isolation; TestFX `switchingTabsRunsTheSelectedCompiledProgram` | Each tab runs its own compiled program, including when switching back. Prevents cross-document output. | Pass |
| AC-05 Open, Save, and Save As | TestFX `opensSavesAndSavesAs` | The editor loads the selected bytes, Save clears the modified marker, and Save As writes a new file without overwriting the original. Verifies file persistence. | Pass |
| AC-06 Close with unsaved edits | TestFX `decliningAndConfirmingClosePreserveTheSavedFile` | No keeps the edited tab. Yes closes it and the saved file retains its previous contents. Verifies both choices at the data-loss boundary. | Pass |
| AC-07 Use the debugger and inspector | TestFX debugger scenario; workflow breakpoint tests | Step exposes instruction state, Continue pauses at the breakpoint and finishes, and Stop ends the session. Checks control wiring and visible state. | Pass |
| AC-08 Manage displayed output | TestFX clear-console and panel-visibility scenarios | Clear empties Console and the program can run again. The View menu hides and shows the bottom panel. | Pass |

Acceptance results include seven Cucumber scenarios and ten TestFX tests.
The smoke selection passed independently as one TestFX test.

## 3. Test batteries and observed results

### Supplied battery

The six files are stored byte-for-byte in [the supplied fixture directory](src/test/resources/battery/provided),
with [expected outcomes](src/test/resources/battery/provided/cases.csv) derived
from their source and comments. There were no separate expected-output files.
Both runtimes initially failed all six at the opening block comment. The
lexer now accepts line and block comments, with regression tests for division
next to a comment, literal delimiters in a string, and unfinished comments.

In the post-fix strict run, **3 of 6** supplied cases met the documented
expectations. Both execution modes produced the same result in every case.

| ID | Supplied file | Expected outcome | Observed outcome in both modes | Result |
| --- | --- | --- | --- | --- |
| SUP-01 | `0.mjj` | Semantic rejection. The source increments a potentially uninitialized `x` and also references undeclared `z`. | `MiniJajaSemanticException` reports uninitialized `x` first. | Pass |
| SUP-02 | `1.mjj` | Print `x (8) = 8` and `x (11) = 11` on separate lines. | Semantic checking rejects `x++` on a path where `x` has no prior assignment. | Fail, DEF-02 |
| SUP-03 | `fact.mjj` | Print `x(5040) = 5040`. | Exact expected line. | Pass |
| SUP-04 | `quick_sort.mjj` | Print the original 20 values, then print them in ascending order. | Exact expected lines, ending in `52 62` on the sorted line. Both lines retain the source program’s trailing spaces. | Pass |
| SUP-05 | `synonymie.mjj` | Print both arrays described in the comments after assignment by alias. | Semantic checking rejects `t = t1` because `t` must be indexed when assigned. | Fail, DEF-03 |
| SUP-06 | `tas.mjj` | Report the allocation failure described at the final `g()` call. | Program finishes with no output. The current heap has no fixed capacity limit. | Fail, DEF-04 |

DEF-02 through DEF-04 track differences from the supplied programs' intended
behavior. DEF-02 involves definite assignment, DEF-03 involves array aliases,
and DEF-04 involves fixed-capacity heap semantics. The source files and strict
expectations remain available to reproduce each discrepancy.

### Project regression battery

The project battery uses one [case manifest](src/test/resources/battery/cases.csv)
and one MiniJaja program per case. The runner compares **each** execution mode
against the case expectation. It checks exact output for successful programs
and the exception class plus a diagnostic fragment where applicable for
rejected programs.

The strict run passed **14 of 14** project cases, for **17 of 20** cases
across both batteries. The results below apply to both
execution modes. Successful values are exact output. Error text is included
where specified in the manifest.

| ID | Input | Expected | Observed | Result |
| --- | --- | --- | --- | --- |
| BAT-01 | Hello World | `Hello World!` | `Hello World!` | Pass |
| BAT-02 | Arithmetic precedence | `14` | `14` | Pass |
| BAT-03 | Loop and both branch outcomes | `6` | `6` | Pass |
| BAT-04 | Recursive factorial | `120` | `120` | Pass |
| BAT-05 | First and last array cells, array length | `17` | `17` | Pass |
| BAT-07 | Zero-iteration loop | `0` | `0` | Pass |
| BAT-08 | Missing semicolon | `ParseException` | `ParseException` | Pass |
| BAT-09 | Invalid token | `TokenMgrError` | `TokenMgrError` | Pass |
| BAT-10 | Wrong number of arguments | `MiniJajaSemanticException`, expects one argument | Same | Pass |
| BAT-11 | Wrong argument type | `MiniJajaSemanticException`, argument 1 of `identity` | Same | Pass |
| BAT-12 | Variable initialized in one branch only | `MiniJajaSemanticException`, has not been initialized | Same | Pass |
| BAT-13 | Reassignment of a constant | `MiniJajaSemanticException`, cannot be reassigned | Same | Pass |
| BAT-14 | Division by zero | `ArithmeticException`, Division by zero | Same | Pass |
| BAT-15 | Array index equal to its length | `IndexOutOfBoundsException`, out of bounds for length 2 | Same | Pass |

## Getting started

To make it easy for you to get started with GitLab, here's a list of recommended next steps.

Already a pro? Just edit this README.md and make it your own. Want to make it easy? [Use the template at the bottom](#editing-this-readme)!

## Add your files

* [Create](https://docs.gitlab.com/user/project/repository/web_editor/#create-a-file) or [upload](https://docs.gitlab.com/user/project/repository/web_editor/#upload-a-file) files
* [Add files using the command line](https://docs.gitlab.com/topics/git/add_files/#add-files-to-a-git-repository) or push an existing Git repository with the following command:

```
cd existing_repo
git remote add origin https://disc.univ-fcomte.fr/cr700-gitlab/projet-amv-2026/groupe-3.git
git branch -M main
git push -uf origin main
```

## Integrate with your tools

* [Set up project integrations](https://disc.univ-fcomte.fr/cr700-gitlab/projet-amv-2026/groupe-3/-/settings/integrations)

## Collaborate with your team

* [Invite team members and collaborators](https://docs.gitlab.com/user/project/members/)
* [Create a new merge request](https://docs.gitlab.com/user/project/merge_requests/creating_merge_requests/)
* [Automatically close issues from merge requests](https://docs.gitlab.com/user/project/issues/managing_issues/#closing-issues-automatically)
* [Enable merge request approvals](https://docs.gitlab.com/user/project/merge_requests/approvals/)
* [Set auto-merge](https://docs.gitlab.com/user/project/merge_requests/auto_merge/)

## Test and Deploy

Use the built-in continuous integration in GitLab.

* [Get started with GitLab CI/CD](https://docs.gitlab.com/ci/quick_start/)
* [Analyze your code for known vulnerabilities with Static Application Security Testing (SAST)](https://docs.gitlab.com/user/application_security/sast/)
* [Deploy to Kubernetes, Amazon EC2, or Amazon ECS using Auto Deploy](https://docs.gitlab.com/topics/autodevops/requirements/)
* [Use pull-based deployments for improved Kubernetes management](https://docs.gitlab.com/user/clusters/agent/)
* [Set up protected environments](https://docs.gitlab.com/ci/environments/protected_environments/)

***

# Editing this README

When you're ready to make this README your own, just edit this file and use the handy template below (or feel free to structure it however you want - this is just a starting point!). Thanks to [makeareadme.com](https://www.makeareadme.com/) for this template.

## Suggestions for a good README

Every project is different, so consider which of these sections apply to yours. The sections used in the template are suggestions for most open source projects. Also keep in mind that while a README can be too long and detailed, too long is better than too short. If you think your README is too long, consider utilizing another form of documentation rather than cutting out information.

## Name
Choose a self-explaining name for your project.

## Description
Let people know what your project can do specifically. Provide context and add a link to any reference visitors might be unfamiliar with. A list of Features or a Background subsection can also be added here. If there are alternatives to your project, this is a good place to list differentiating factors.

## Badges
On some READMEs, you may see small images that convey metadata, such as whether or not all the tests are passing for the project. You can use Shields to add some to your README. Many services also have instructions for adding a badge.

## Visuals
Depending on what you are making, it can be a good idea to include screenshots or even a video (you'll frequently see GIFs rather than actual videos). Tools like ttygif can help, but check out Asciinema for a more sophisticated method.

## Installation
Within a particular ecosystem, there may be a common way of installing things, such as using Yarn, NuGet, or Homebrew. However, consider the possibility that whoever is reading your README is a novice and would like more guidance. Listing specific steps helps remove ambiguity and gets people to using your project as quickly as possible. If it only runs in a specific context like a particular programming language version or operating system or has dependencies that have to be installed manually, also add a Requirements subsection.

## Usage
Use examples liberally, and show the expected output if you can. It's helpful to have inline the smallest example of usage that you can demonstrate, while providing links to more sophisticated examples if they are too long to reasonably include in the README.

## Support
Tell people where they can go to for help. It can be any combination of an issue tracker, a chat room, an email address, etc.

## Roadmap
If you have ideas for releases in the future, it is a good idea to list them in the README.

## Contributing
State if you are open to contributions and what your requirements are for accepting them.

For people who want to make changes to your project, it's helpful to have some documentation on how to get started. Perhaps there is a script that they should run or some environment variables that they need to set. Make these steps explicit. These instructions could also be useful to your future self.

You can also document commands to lint the code or run tests. These steps help to ensure high code quality and reduce the likelihood that the changes inadvertently break something. Having instructions for running tests is especially helpful if it requires external setup, such as starting a Selenium server for testing in a browser.

## Authors and acknowledgment
Show your appreciation to those who have contributed to the project.

## License
For open source projects, say how it is licensed.

## Project status
If you have run out of energy or time for your project, put a note at the top of the README saying that development has slowed down or stopped completely. Someone may choose to fork your project or volunteer to step in as a maintainer or owner, allowing your project to keep going. You can also make an explicit request for maintainers.
