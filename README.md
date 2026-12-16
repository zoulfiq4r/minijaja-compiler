# MiniJaja and JajaCode — Groupe 3

This JavaFX workbench lets you write, run and debug MiniJaja programs. It can
interpret a program directly or compile it to JajaCode and run it on a stack-based
virtual machine. The comparison view shows whether both paths produce the same
output, stack and heap at the end of `main`, before cleanup.

## Run the application

Install **JDK 25** and **Maven**, then run this command from the project root.

```bash
mvn javafx:run
```

On Linux, JavaFX also needs Pango and fontconfig. The [GitLab CI configuration](.gitlab-ci.yml)
lists the packages used by the Linux runner.

## Try a MiniJaja program

Replace the contents of the editor with this program. It adds the integers
from 1 to 4 and prints `10`.

```java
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

1. Press **F6** to compile, then **F5** to run. Check the **Console** for the result.
2. Press **Ctrl+F5** to inspect the numbered JajaCode instructions.
3. Press **Ctrl+Shift+F5** to compare both execution paths. Look for `i = 5` and
   `total = 10` in the two stacks.

**Compile** combines all non-empty tabs and uses the active file's `main` as
the entry point. **Compare** runs only the active tab. After editing a file,
compile again before running or debugging.

## Debug and inspect

Enter a JajaCode instruction number and click **Toggle Breakpoint**. Press
**F7** to start debugging, **F8** to step through one instruction or **F9** to
continue to the next breakpoint. The **Memory** panel shows the stack and heap.
Press **Shift+F9** to end the session.

For a quick check, replace `int total = 0;` with `int total = true;` and compile
again. The **Problems** panel reports a type error before code generation.

## Tests and coverage

| Command | Purpose |
| --- | --- |
| `mvn test` | Run unit, integration and JavaFX tests |
| `mvn clean test -Pcoverage` | Generate the JaCoCo report in `target/artifacts/coverage/index.html` |
| `mvn test -Dtest=MiniJajaBatteryTest -Dminijaja.strictBattery=true` | Check both execution paths against the expected outputs and errors |

The [test programs](src/test/resources/battery/) include recursion, array
operations, sorting and error cases. The [JavaCC/JJTree grammar](src/main/jjtree/MiniJaja.jjt)
defines the language syntax.

## CI and releases

GitLab CI builds the application and runs the tests with coverage. When
`SONAR_TOKEN` is available, a failed SonarQube quality gate blocks deployment.
With Nexus credentials configured, the default branch publishes snapshots
and tags matching `vX.Y.Z` publish releases.
