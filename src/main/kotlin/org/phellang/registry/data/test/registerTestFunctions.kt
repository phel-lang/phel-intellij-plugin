package org.phellang.registry.data.test

import org.phellang.registry.CompletionInfo
import org.phellang.registry.DocumentationInfo
import org.phellang.registry.DocumentationLinks
import org.phellang.registry.DeprecationInfo
import org.phellang.registry.PhelFunction

import org.phellang.registry.PhelCompletionPriority

internal fun registerTestFunctions(): List<PhelFunction> = listOf(
    PhelFunction(
        namespace = "test",
        name = "test/*event-hook*",
        signature = "",
        completion = CompletionInfo(
            tailText = "Observer for every reporter event of a run, called after the configured reporters with the same e...",
            priority = PhelCompletionPriority.TEST_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Observer for every reporter event of a run, called after the configured reporters with the same event map; nil by default. Lets a host observe a run without replacing its reporters: the PHP test runner installs one to attribute coverage per test through the <code>:begin-test</code> and <code>:end-test</code> events.
""",
            example = "(binding [*event-hook* (fn [event] (when (= :end-test (:type event)) (println (:test-name event))))]\n  (run-tests {} 'my-app.test))",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L119",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/*testing-contexts*",
        signature = "",
        completion = CompletionInfo(
            tailText = "Stack of testing context strings, most recent first",
            priority = PhelCompletionPriority.TEST_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = "Stack of testing context strings, most recent first.",
            example = null,
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L22",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/add-reporter!",
        signature = "(add-reporter! reporter-fn)",
        completion = CompletionInfo(
            tailText = "Appends reporter-fn to the active reporter set",
            priority = PhelCompletionPriority.TEST_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Appends <code>reporter-fn</code> to the active reporter set. Returns the updated reporter list.
""",
            example = "(add-reporter! tap-reporter)",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L53",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/are",
        signature = "(are argv expr & args)",
        completion = CompletionInfo(
            tailText = "Checks multiple assertions with a template expression",
            priority = PhelCompletionPriority.MACROS,
        ),
        documentation = DocumentationInfo(
            summary = """
Checks multiple assertions with a template expression.<br />
  <code>argv</code> is a vector of template variables, <code>expr</code> is the assertion template,<br />
  and the remaining <code>args</code> are partitioned by <code>(count argv)</code> to fill the template.<br />
  Template variables are substituted lexically at macro-expansion time, so<br />
  literal collection cells (e.g. <code>()</code>, <code>[]</code>, <code>{}</code>) are preserved as data and<br />
  are not evaluated as code.
""",
            example = "(are [x y] (= x y)\n  2 (+ 1 1)\n  4 (* 2 2))",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L518",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/assert-expr",
        signature = "(assert-expr & args)",
        completion = CompletionInfo(
            tailText = "Public extension point for the is macro: an open multimethod dispatched on the first symbol of th...",
            priority = PhelCompletionPriority.TEST_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Public extension point for the <code>is</code> macro: an open multimethod dispatched on<br />
  the first symbol of the asserted form (or <code>:default</code> for non-list forms and for<br />
  lists not starting with a symbol).<br /><br />
Extend it with <code>(defmethod phel.test/assert-expr 'my-form [message form] ...)</code>,<br />
  returning a quoted form for <code>is</code> to evaluate. Methods must be loaded before any<br />
  <code>is</code> form using their dispatch value is expanded.
""",
            example = null,
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L390",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/assert-expr-methods",
        signature = "",
        completion = CompletionInfo(
            tailText = "Dispatch table for the assert-expr multimethod: a map of dispatch value to implementing function",
            priority = PhelCompletionPriority.TEST_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Dispatch table for the <code>assert-expr</code> multimethod: a map of dispatch value to implementing function. Registered through <code>defmethod</code>; not meant to be written directly.
""",
            example = null,
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L390",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/assert-expr-prefers",
        signature = "",
        completion = CompletionInfo(
            tailText = "Preference table for the assert-expr multimethod, resolving ambiguity between two matching dispat...",
            priority = PhelCompletionPriority.TEST_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Preference table for the <code>assert-expr</code> multimethod, resolving ambiguity between two matching dispatch values. Registered through <code>prefer-method</code>; not meant to be written directly.
""",
            example = null,
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L390",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/clear-reporters!",
        signature = "(clear-reporters!)",
        completion = CompletionInfo(
            tailText = "Removes every registered reporter",
            priority = PhelCompletionPriority.TEST_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = "Removes every registered reporter. Returns an empty vector.",
            example = "(clear-reporters!)",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L60",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/deftest",
        signature = "(deftest test-name & body)",
        completion = CompletionInfo(
            tailText = "Defines a test function",
            priority = PhelCompletionPriority.MACROS,
        ),
        documentation = DocumentationInfo(
            summary = """
Defines a test function.<br /><br />
Metadata attached to <code>test-name</code> is forwarded to the defined function so selectors can inspect it at runtime. <code>^:integration</code> (shorthand for <code>{:integration true}</code>) and <code>^{:tags [:integration :slow]}</code> multi-tag maps are both honoured.
""",
            example = "(deftest test-add)",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L474",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/do-report",
        signature = "(do-report m)",
        completion = CompletionInfo(
            tailText = "Add file and line information to a test result and call report",
            priority = PhelCompletionPriority.TEST_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Add file and line information to a test result and call report. If you are writing a custom assert-expr method, call this function to pass test results to report.
""",
            example = "(do-report {:state :pass :type :any :message \"ok\"})",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L228",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/focused-run?",
        signature = "(focused-run?)",
        completion = CompletionInfo(
            tailText = "Whether the current (or last) run-tests call was narrowed to ^:focus tests",
            priority = PhelCompletionPriority.PREDICATE_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Whether the current (or last) <code>run-tests</code> call was narrowed to <code>^:focus</code><br />
  tests. A host can turn that into a failure in CI, where a focus left in<br />
  by mistake would otherwise pass a run that tested almost nothing.
""",
            example = "(focused-run?) ; =&gt; false",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L1503",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/get-failed-tests",
        signature = "(get-failed-tests)",
        completion = CompletionInfo(
            tailText = "Returns the names (ns/test-name) of tests that failed or errored in the last run",
            priority = PhelCompletionPriority.TEST_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Returns the names (<code>ns/test-name</code>) of tests that failed or errored in the last run. Used by <code>--parallel</code> orchestration to aggregate last-failed lists across worker processes.
""",
            example = "(get-failed-tests) ; =&gt; [\"my-app/foo-test\"]",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L1858",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/get-reporters",
        signature = "(get-reporters)",
        completion = CompletionInfo(
            tailText = "Returns the currently registered reporter functions as a vector",
            priority = PhelCompletionPriority.TEST_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = "Returns the currently registered reporter functions as a vector.",
            example = "(get-reporters)",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L67",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/get-stats",
        signature = "(get-stats)",
        completion = CompletionInfo(
            tailText = "Returns the current test statistics as a hash-map with :failed and :counts keys",
            priority = PhelCompletionPriority.TEST_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Returns the current test statistics as a hash-map with :failed and :counts keys.
""",
            example = "(get-stats) ; =&gt; {:failed [], :skipped [], :counts {:failed 0, :error 0, :pass 0, :skipped 0, :total 0}}",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L1846",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/is",
        signature = "(is form & [message])",
        completion = CompletionInfo(
            tailText = "Asserts that an expression is true",
            priority = PhelCompletionPriority.MACROS,
        ),
        documentation = DocumentationInfo(
            summary = "Asserts that an expression is true.",
            example = "(is (= 4 (+ 2 2)))",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L462",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/output?",
        signature = "(output? expected body)",
        completion = CompletionInfo(
            tailText = "Assertion form for is: passes when body prints exactly expected",
            priority = PhelCompletionPriority.MACROS,
        ),
        documentation = DocumentationInfo(
            summary = """
Assertion form for <code>is</code>: passes when <code>body</code> prints exactly <code>expected</code>. It has no meaning outside <code>is</code>, and fails there.
""",
            example = "(is (output? \"hi\" (print \"hi\")))",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L437",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/register-reporter!",
        signature = "(register-reporter! name reporter-fn)",
        completion = CompletionInfo(
            tailText = "Registers a custom reporter function under name (keyword or keyword-castable string)",
            priority = PhelCompletionPriority.TEST_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Registers a custom reporter function under <code>name</code> (keyword or keyword-castable string). Returns <code>name</code>.
""",
            example = "(register-reporter! :my-reporter (fn [event] ...))",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L1326",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/report",
        signature = "(report & args)",
        completion = CompletionInfo(
            tailText = "Records a test-framework event and dispatches it to the active reporters",
            priority = PhelCompletionPriority.TEST_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Records a test-framework event and dispatches it to the active<br />
  reporters. <code>data</code> must contain a <code>:type</code> key (<code>:pass</code>, <code>:failed</code>,<br />
  <code>:error</code>, <code>:begin-test</code>, <code>:end-test</code>, <code>:begin-test-ns</code>, <code>:end-test-ns</code>,<br />
  <code>:begin-test-run</code>, <code>:summary</code>, or a user-defined event). The default methods for<br />
  assertion outcomes update the internal stats and invoke every<br />
  registered reporter. Other event types flow straight through to the<br />
  reporter set. Extend by registering<br />
  <code>(defmethod report :custom-type [event] ...)</code>.
""",
            example = null,
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L167",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/report-methods",
        signature = "",
        completion = CompletionInfo(
            tailText = "Dispatch table for the report multimethod: a map of dispatch value to implementing function",
            priority = PhelCompletionPriority.TEST_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Dispatch table for the <code>report</code> multimethod: a map of dispatch value to implementing function. Registered through <code>defmethod</code>; not meant to be written directly.
""",
            example = null,
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L167",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/report-prefers",
        signature = "",
        completion = CompletionInfo(
            tailText = "Preference table for the report multimethod, resolving ambiguity between two matching dispatch va...",
            priority = PhelCompletionPriority.TEST_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Preference table for the <code>report</code> multimethod, resolving ambiguity between two matching dispatch values. Registered through <code>prefer-method</code>; not meant to be written directly.
""",
            example = null,
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L167",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/reset-stats",
        signature = "(reset-stats)",
        completion = CompletionInfo(
            tailText = "Resets the test statistics to their initial state",
            priority = PhelCompletionPriority.TEST_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Resets the test statistics to their initial state. Call this before running a new batch of tests to get fresh results.
""",
            example = "(reset-stats)",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L1833",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/resolve-reporter",
        signature = "(resolve-reporter name)",
        completion = CompletionInfo(
            tailText = "Returns the reporter function registered for name (keyword or string)",
            priority = PhelCompletionPriority.TEST_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Returns the reporter function registered for <code>name</code> (keyword or string). Checks user-registered reporters before the built-in set. Returns <code>nil</code> if the name is unknown.
""",
            example = "(resolve-reporter :junit-xml)",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L1317",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/restore-stats",
        signature = "(restore-stats saved)",
        completion = CompletionInfo(
            tailText = "Restores test statistics from a previously saved state",
            priority = PhelCompletionPriority.TEST_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = "Restores test statistics from a previously saved state.",
            example = "(restore-stats saved)",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L1852",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/run-tests",
        signature = "(run-tests options & namespaces)",
        completion = CompletionInfo(
            tailText = "Runs all tests in the given namespaces",
            priority = PhelCompletionPriority.TEST_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Runs all tests in the given namespaces. When <code>:list-only</code> is true,<br />
  prints the discovered tests and skips execution.<br /><br />
Recognized option keys include <code>:filter</code>, <code>:filters</code>, <code>:include</code>,<br />
  <code>:exclude</code>, <code>:ns-patterns</code>, <code>:fail-fast</code>, <code>:stack-trace</code>, <code>:reporters</code>,<br />
  <code>:junit-output</code>, <code>:list-only</code>, <code>:only-tests</code>, <code>:last-failed-file</code>,<br />
  <code>:slowest</code>, <code>:repeat</code> (run the selected tests N times), <code>:seed</code><br />
  (integer seed for the order RNG), <code>:random-order</code> (shuffle tests<br />
  per namespace), and <code>:output-to-stderr</code> (what the tests print goes to<br />
  stderr, so only the reporters write to stdout).
""",
            example = "(run-tests {} 'my-app\\test)",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L1796",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/set-junit-output!",
        signature = "(set-junit-output! path)",
        completion = CompletionInfo(
            tailText = "Configures the output path the JUnit reporter writes to",
            priority = PhelCompletionPriority.TEST_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Configures the output path the JUnit reporter writes to. When <code>nil</code>, the XML is printed to stdout.
""",
            example = "(set-junit-output! \"build/junit.xml\")",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L1183",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/set-reporters!",
        signature = "(set-reporters! reporters)",
        completion = CompletionInfo(
            tailText = "Replaces the active reporter set with reporters (a sequence of single-argument functions)",
            priority = PhelCompletionPriority.TEST_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Replaces the active reporter set with <code>reporters</code> (a sequence of single-argument functions). Returns the new reporter list.
""",
            example = "(set-reporters! [my-reporter-fn])",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L46",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/skip!",
        signature = "(skip! & [reason])",
        completion = CompletionInfo(
            tailText = "Stops the current test here and reports it as skipped with reason; assertions made before the cal...",
            priority = PhelCompletionPriority.TEST_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Stops the current test here and reports it as skipped with <code>reason</code>;<br />
  assertions made before the call are kept. For conditions only known at<br />
  run time (a missing extension, no network); a condition known when the<br />
  test is written belongs in <code>^{:skip "reason"}</code> on the <code>deftest</code>. Call<br />
  it from the test body, not inside <code>is</code>, which catches everything a form<br />
  throws and would report it as an error.
""",
            example = "(deftest needs-redis (when-not (redis-up?) (skip! \"no redis\")) (is ...))",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L1581",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/successful?",
        signature = "(successful?)",
        completion = CompletionInfo(
            tailText = "Checks if all tests passed",
            priority = PhelCompletionPriority.PREDICATE_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = "Checks if all tests passed.",
            example = "(successful?) # =&gt; true",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L1839",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/testing",
        signature = "(testing context & body)",
        completion = CompletionInfo(
            tailText = "Adds a testing context string",
            priority = PhelCompletionPriority.MACROS,
        ),
        documentation = DocumentationInfo(
            summary = """
Adds a testing context string. Used inside deftest to describe a group of assertions. The context string is prepended to failure messages for better diagnostics.
""",
            example = "(deftest test-math\n  (testing \"addition\"\n    (is (= 2 (+ 1 1)))))",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L491",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/thrown-with-msg?",
        signature = "(thrown-with-msg? exception-class regex & body)",
        completion = CompletionInfo(
            tailText = "Assertion form for is: passes when body throws an instance of exception-class whose message match...",
            priority = PhelCompletionPriority.MACROS,
        ),
        documentation = DocumentationInfo(
            summary = """
Assertion form for <code>is</code>: passes when <code>body</code> throws an instance of <code>exception-class</code> whose message matches <code>regex</code>. It has no meaning outside <code>is</code>, and fails there.
""",
            example = "(is (thrown-with-msg? InvalidArgumentException #\"bad\" (throw (new InvalidArgumentException \"bad input\"))))",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L431",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/thrown?",
        signature = "(thrown? exception-class & body)",
        completion = CompletionInfo(
            tailText = "Assertion form for is: passes when body throws an instance of exception-class, or of a subclass",
            priority = PhelCompletionPriority.MACROS,
        ),
        documentation = DocumentationInfo(
            summary = """
Assertion form for <code>is</code>: passes when <code>body</code> throws an instance of <code>exception-class</code>, or of a subclass. It has no meaning outside <code>is</code>, and fails there.
""",
            example = "(is (thrown? InvalidArgumentException (throw (new InvalidArgumentException \"bad\"))))",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L425",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/use-fixtures",
        signature = "(use-fixtures fixture-type & fns)",
        completion = CompletionInfo(
            tailText = "Registers fixture functions for the current namespace",
            priority = PhelCompletionPriority.TEST_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Registers fixture functions for the current namespace.<br /><br />
<code>fixture-type</code> is either <code>:each</code> (wraps every individual test) or<br />
  <code>:once</code> (wraps the whole run in a single function). Each fixture is<br />
  a function of one argument — a thunk <code>(fn [])</code> representing the tests<br />
  to run — and is expected to invoke that thunk somewhere in its body.<br /><br />
Calling <code>use-fixtures</code> with no fixture functions removes all fixtures<br />
  of that type previously registered on the namespace.
""",
            example = "(use-fixtures :once (fn [t] (setup) (t) (teardown)))",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L1384",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/with-isolated-reporters",
        signature = "(with-isolated-reporters reporters & body)",
        completion = CompletionInfo(
            tailText = "Installs reporters as the only active reporter set while body runs, then restores the previously ...",
            priority = PhelCompletionPriority.MACROS,
        ),
        documentation = DocumentationInfo(
            summary = """
Installs <code>reporters</code> as the only active reporter set while <code>body</code> runs, then restores the previously registered reporters. Returns the value of the last form in <code>body</code>. Use it to capture the events a piece of code emits without permanently replacing the reporters the surrounding run relies on. The previous reporter set is restored even when <code>body</code> throws.
""",
            example = "(let [events (atom [])]\n  (with-isolated-reporters [(fn [event] (swap! events conj (:type event)))]\n    (report {:type :pass :state :pass}))\n  (deref events)) ; =&gt; [:pass]",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L1886",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "test",
        name = "test/with-isolated-stats",
        signature = "(with-isolated-stats & body)",
        completion = CompletionInfo(
            tailText = "Runs body against a freshly reset statistics accumulator and returns the stats map that body prod...",
            priority = PhelCompletionPriority.MACROS,
        ),
        documentation = DocumentationInfo(
            summary = """
Runs <code>body</code> against a freshly reset statistics accumulator and returns the stats map that <code>body</code> produced, then restores the statistics the caller had before. Use it when asserting on the outcome of assertions under test, so their pass/fail counts never leak into the surrounding run. Wrap <code>body</code> in <code>with-output-buffer</code> to swallow the reporter output those assertions emit. The caller's statistics are restored even when <code>body</code> throws.
""",
            example = "(:counts (with-isolated-stats (with-output-buffer (is (= 1 2))))) ; =&gt; {:failed 1, :error 0, :pass 0, :skipped 0, :total 1}",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0-rc3/src/phel/test.phel#L1874",
                docs = "",
            ),
        ),
    )
)
