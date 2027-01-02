# Changelog

All notable changes to the Phel IntelliJ plugin are documented here.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

Entries are reconstructed from the git history. Each release notes the bundled Phel API registry version where it was
refreshed, since completion, hover and arity checking are all driven by it.

## [Unreleased]

### Changed

- Registry refreshed to **Phel 1.1.0**. Documentation links now point at the 1.1.0 sources. `meta` and `instance?` are
  functions, and `doall` and `dorun` take a count.

### Fixed

- `(for [x xs] ...)` and `(dofor [x xs] ...)`, which Phel 1.1 reads as Clojure does, are no longer marked as an error.
  What is wrong in the vector of a loop is described with the words of Phel 1.1.
- Code that Phel skips (a form after `#_`, a branch of a `#?(...)` for another platform) is no longer marked for an unused
  name, a missing namespace, a wrong number of arguments and the like. A broken number, keyword, string, character or
  regex is marked there now, as Phel rejects it even in skipped code.
- In quoted data, an unused parameter, a deprecated function, an old `|(...)` and an old map pattern are not marked.
- A `#_` with no form behind it, as in `(f #_)`, is marked: Phel cannot read the file.
- **Surround With** puts the brackets around a form that is selected as a whole, such as a `(...)`. They went inside it.
- A name that a macro's template binds for the code it puts in, such as the `it` of `` `(let [it 1] ~@body) ``, is no
  longer marked as never used.
- A binding is marked as shadowing an outer one only where that one is known: not in the value of the outer one, nor in
  the `else` of an `if-let`. A name in a macro's template does not shadow a local of the macro. One that hides a parameter
  of a method, a `defmethod` or a `letfn` function is marked now.
- A `#?@(...)` gets its colors while you type it. The `#` could stay red.
- **Parameter Info** makes the next parameter bold as soon as a space is typed. It stayed on the one before, and in
  `(greet )` none was bold.
- **New > Phel File** gives a name with a dot its whole namespace: `user.service` got `(ns app.user)`.
- The severity that you set for **Unresolved symbol**, **Shadowed let binding** and **Import of an unknown PHP class** in
  **Settings > Editor > Inspections** is used. The marks had a fixed one.
- **New > Phel File** makes the folder of a name with a slash, such as `admin/user`. It refused such a name.
- `deftest`, `is`, `are`, `testing`, `deftrace`, `defbench` and `defspec` are reported when the file does not refer them.
  Phel rejects them then. So is `import`, which Phel does not have.
- **New > Phel File** in the folder `app-lib` beside the project `app` no longer starts the namespace with `-lib`.
- Renaming or moving a file changes the `(load ...)`, `(load-file ...)` and `(:require-file ...)` that name it. Renaming
  a file that a `load` names failed with an error.
- A namespace in the wrong case, as in `jSON/encode`, is reported as one that does not exist. The offered import of
  `phel.json` did not help.
- The preview in **Settings > Editor > Color Scheme > Phel Lang** has a sample for characters, tagged literals, a dot
  and bad characters. Changing one of these colors showed nothing.
- A project with several `composer.json` finds the standard library in the `vendor/` that holds Phel. It looked in one of
  them only.
- A name in a `#(...)` is checked like any other. An unknown namespace or function there had no mark, and the missing
  import was not offered.
- The division function behind a namespace, as in `(c// 6 3)` with `phel.core :as c`, has its documentation, parameters,
  color and definition. The plugin did not know the name.
- `(is (thrown? ...))` is no longer marked as an unknown name in a file that does not refer `thrown?`: `is` knows it, as
  it knows `thrown-with-msg?`, `output?` and what a project adds with `(defmethod phel.test/assert-expr ...)`.
- An unknown name in a method of a record, a type, a struct or an enum is marked. Phel rejects it, and the editor showed
  nothing.
- The names in the tag of a parameter or a field, as in `^{:tag (int float string)}`, are read as types. `string` was
  marked there as an unknown name, and `int` as a call with a wrong number of arguments.
- The names that a macro of the project binds are no longer marked as unknown when the macro is called with its
  namespace, as in `(db/with-conn [conn 1] (inc conn))`. The same goes for the names in a `t/are`.
- The shortcuts for slurp, barf, wrap, splice and raise work in a project with Prettier too. In PhpStorm their first keys,
  `Ctrl+Alt+Shift+P` (`Cmd+Alt+Shift+P` on a Mac), ran **Reformat with Prettier** at once.

## [1.9.0] - 2026-12-27

### Added

- Completion and hover documentation for PHP's random functions, such as `php/random_int`, `php/random_bytes`,
  `php/rand` and `php/mt_rand`, and for `php/clamp`, which is new in PHP 8.6.
- Completion and hover documentation for 622 more PHP functions, such as `php/password_hash`, `php/hash`,
  `php/error_log`, `php/ob_start`, `php/getenv`, `php/curl_exec` and `php/session_start`, from the extensions in the
  official PHP Docker image.
- PHP functions that PHP deprecated, such as `php/strftime`, `php/spl_object_hash` and the `php/mb_ereg` family, are
  struck through and reported, with the PHP version and, where the PHP docs give one, the reason or what to use
  instead. They come last in completion.
- Completion and hover documentation for 107 more PHP functions: aliases such as `php/join` and `php/sizeof`, the
  function form of date and `XMLWriter` methods, such as `php/date_add` and `php/xmlwriter_text`, and
  `php/getimagesize` and its siblings. A deprecated alias, such as `php/is_long`, comes with a quick-fix that calls
  the function it stands for.
- **Rename** asks before it goes on when the new name is taken, and shows each place that would break or mean something
  else: an alias or a function that has the name, or the `(count xs)` in a function whose parameter becomes `count`.
- An import of a PHP class that does not exist, such as a `(:use App.User)` whose class was moved outside the IDE, is
  marked. Phel stops there with "Cannot import unknown PHP symbol". When one other class has that name, a quick-fix
  imports it. This needs the PHP plugin, which PhpStorm has.

### Changed

- **Rename** (**Shift+F6**) works right in the editor: type the new name, press Enter, and all files change. It opened a
  dialog, which now comes with a second **Shift+F6**.
- Completion lists the functions of your project before native PHP functions.
- Highlighting takes less time and memory, most of all in large files.
- The IDE parses a file again after each edit. That takes less than half of the work now, and a third of the memory.
- After an edit inside a function only that function is highlighted again. It was the whole file, and every other open
  file.
- Opening a project no longer reads all of its Phel files. What they define is kept on disk, like the indexes of other
  languages, and only a changed file is read again.
- With the caret on the name of a definition, the plugin no longer loads every file that requires its namespace.
- With the caret on a function of `phel.core`, the plugin no longer parses all files of `phel.core` again each time, only
  the one that defines it. Highlighting a file of `phel.core` itself parses fewer of the others too.
- The functions of Phel and PHP load faster and take less memory. The texts of their documentation are read when you
  hover over one.
- Opening a test from the test results no longer parses all Phel files of the project.
- Keywords have their color as soon as you type them, and in the diff view and the preview of the color settings too. It
  came a moment later, and only in the editor. The setting **Keywords (semantic)** is now called **Keywords**.

### Fixed

- Parameter hints and the parameter popup (**Ctrl+P**) named the wrong parameters in a threading macro: in
  `(-> user (assoc :name "Ann"))` they took `:name` for the first argument. Quoted lists and the methods of a protocol,
  which are no calls, have no hints any more, and neither have definitions such as `(defrecord Point [x y])`.
- In a `case` that is a step of a threading macro, such as `(-> x (case 1 y 0))`, the results were taken for the
  constants: `y` was reported as never used, and a repeated constant was not reported.
- **Optimize Imports**, **Remove unused import** and **Remove duplicate import** deleted the whole `(:require ...)`,
  with the namespaces in it that the file still used. They now remove only the one that is not needed.
- **Remove unused let binding** could leave code that does not run: `(for [x :in xs] 1)` became `(for [xs] 1)`,
  `[a 1 x 2 b 3]` became `[a 1b 3]`, and in `[[x y] p]` it deleted `y` as well. It now removes a plain name of a `let`
  with its value, and is not offered anywhere else.
- **Extract Function** gave the new function parameters that do not exist when the selection held a function with
  several arities, such as `(fn ([x] x) ([x y] y))`. It also left out a local whose name the selection binds again
  somewhere else, as in `(+ x ((fn [x] x) 1))`.
- **Extract Variable** could move an expression to a place where its names do not exist, such as out of a `fn` into the
  `let` around it, or where it runs when it did not before, such as out of a branch of an `if` or out of a `try`. The
  new `let` now stays inside the form that binds the names or decides whether the expression runs.
- **Extract Variable** and **Extract Function** no longer accept a part of a quote or of a macro's template, a step of a
  threading macro such as the `(foo y)` of `(-> x (foo y))`, a list that is no call such as a `catch`, or a `recur`
  without its loop, and **Extract Function** no longer accepts the `%` of a `#(...)` around the selection. What they
  made of those did not run.
- **Slurp** did nothing at the end or the start of a form that has no neighbour there. It now pulls a form into the
  closest form around the caret that has one.
- **Slurp** and **Barf** next to a form discarded with `#_` could discard another form as well, or bring the discarded
  one back. They now pass over it like over a comment.
- **Raise** removed the form around the right one too when the caret was inside a name: raising `bar` in `(x (a bar))`
  left `bar` instead of `(x bar)`. It also dropped what is written before a name, such as the `@` of `@counter`, and
  brought back a form discarded with `#_`.
- Completion offered functions where an `ns` form takes none. While you typed an alias after `:as`, Enter could replace
  it with the name of a function.
- A name that only an `:or` default of a later pattern reads, the `a` of `(let [a 1 {:keys [n] :or {n a}} m] n)`, is no
  longer reported as unused.
- A second `(:require ...)` of a namespace is no longer reported as a duplicate when it adds an alias or a referred
  name.
- The second name of a vector pattern, the `b` of `(let [[a b] xs] ...)`, counts as a declaration, as the first one
  does: **Go to Declaration** on it leads to its usages.
- A parameter list after a discarded one, as in `(defn f #_[y] [x] x)`, is read as the function's parameters.
- PHP functions that can be called in several ways show every form. `php/strtr`, `php/array_keys`, `php/implode`,
  `php/strtok`, `php/setlocale`, `php/max` and `php/min` showed only the first one.
- New Phel files start with `(ns app.main)`; they used the deprecated `(ns app\main)`.
- A require that completion or a quick-fix adds, and the namespace a quick-fix suggests, are written with dots, such as
  `app.util`, also when the file of that namespace still says `(ns app\util)`.
- Completing `string/join` adds `(:require phel.string)` in a file that requires a namespace of your own with the same
  last part under an alias, such as `(:require app.string :as s)`. The require was missing.
- Go to declaration on `s/join` with `(:require app.string :as s)` opens your function. It went to the one in
  `phel.string` first.
- Completion offers the names of a macro behind a `~` in its template, also where a new name is written otherwise:
  `(defn f [~@args] ...)`.
- Completion works in the default value of a parameter, as in `(defn f [{:keys [n] :or {n (inc 1)}}] n)`. It offered
  nothing there.
- Go to declaration on a name that `:refer` brings in and that the file defines too opens the definition in the file for
  the calls below it, as Phel 1.0 calls that one there.
- Go to declaration opens a definition that is commented out, such as `#_(defn total ...)`, only when there is no other.
- Renaming a namespace leaves a definition of the same name alone, as in `(ns config)` with a `(def config {})`, and
  renaming the definition leaves the namespace alone.
- Renaming a namespace also changes the calls that are written with it: `(app.main/run 1)`, and `(main/run 1)` or
  `::main/key` in a file that requires it without an alias. They kept the old name, which broke them.
- Renaming an alias, such as the `u` of `(:require app.util :as u)`, changes its uses: `u/run` and `::u/key`. Only the
  `(:require ...)` changed. **Find Usages** on an alias lists them.
- **Go to Declaration** on the `u` of `u/run` leads to the alias, and on the `app.main` of `app.main/run` to the
  namespace. Both led nowhere.
- Renaming a definition leaves an alias of the same name alone, as in `(:require app.util :as u)` with a `(def u 1)`.
- Renaming a definition that has exactly one use, and **Find Usages** on it, work on the definition. The IDE took the
  use for it, so renaming a `(defrecord Person [name])` left its `->Person` and `Person?` as they were, and **Find
  Usages** listed the definition itself.
- **Rename** and **Find Usages** work with the caret on a key that has a namespace, as in `{:keys [user/id]}`. Unless the
  name had exactly one use, they found nothing there.
- **Go to Declaration**, **Rename** and **Find Usages** work with the caret right behind a name such as `valid?` or
  `swap!`. They found nothing there.
- `(Person. "Ann")`, the short form that makes a record, counts as a use of `(defrecord Person [name])`. **Rename** left
  it as it was, and **Go to Declaration** and **Find Usages** did not know it.
- Renaming a `(defrecord Person [name])` also changes the type tags of its namespace that name it, as in
  `(defn greet [^Person p] ...)`. They kept the old name, and `(greet p)` then failed with a type error. **Go to
  Declaration**, **Find Usages** and **Safe Delete** know them too. It is the same for `defstruct`, `deftype`,
  `definterface`, `defexception` and `defenum`.
- Renaming a PHP class changes the Phel code that uses it: `(:use App.User)`, `(User. 1)`, `(User/create)`, `App.User`
  and type tags such as `^?User`, but not a name in a string. It broke the code: the import became `(:use Client)`,
  `^?User` became `^Client`, and calls kept the old name.
- Moving a PHP class (**F6**) changes the full name of the class in Phel code too: `(:use App.User)` becomes
  `(:use App.Model.User)`. So does moving or renaming a whole PHP namespace. The IDE changed the PHP code only, and Phel
  stopped with "Cannot import unknown PHP symbol".
- **Go to Declaration**, **Find Usages** and **Rename** work on the name of a PHP class at every place in Phel code, as
  in `(new User 1)`, `(User/create)`, `(catch User e ...)` and the `Team` of `^User|Team`. They found nothing there, or
  another class, and **Rename** at `(User. 1)` took the constructor for the class.
- **Rename** at `(User. 1)` keeps the dot when the IDE does not know the class.
- **Go to Declaration**, **Find Usages** and **Rename** know the static field in `User/$count` and the method in
  `User/.getName`. They took both for the class, and a rename in PHP left the Phel code as it was.
- `(User/instance)` is the method of that name only. A static field `$instance` was taken for it as well, so renaming the
  field broke the call.
- Completion after `User/` inserts `User/$count` and `User/.getName`, as Phel wants them. It inserted `User/count` and
  `User/getName`, which do not run. It no longer offers fields that need an object.
- Renaming a PHP method in the editor works in a file that names its class in two ways, as in `(User/create)` and
  `(\App\User/create)`. It ended in an IDE error.
- PhpStorm no longer marks PHP code as unused when Phel code uses it: a class, a function, a constant, or a method, a
  field or a constant of a class.
- After a **Rename** in a Phel file, recent IDE versions such as 2026.3 reported an internal error, "Read access is
  allowed from inside read-action only". The name was changed all the same.
- `(stdClass.)` and `(new stdClass)` are no longer reported as unknown names.
- Renaming keeps the space around each use as it is. It removed commas and changed indents, so `[run a, run]` became
  `[walk a walk]`. The quick-fixes for a deprecated function and for a wrong namespace in a `(:require ...)` did the same.
- Renaming a name with many uses is about three times as fast.
- Hover on a private function of your own shows its parameters and its documentation. It said "Symbol", or showed the
  function of `phel.core` that has the same name.
- Go to declaration works on a Clojure name in a require, such as `(:require clojure.string)`, and on core functions in
  a project that contains `phel.core` itself, such as Phel's own repository.
- Go to declaration works on a constructor call with the full name of the class, such as `(\DateTime. "now")`.
- A `phel.*` namespace that is newer than the plugin is no longer reported as missing in a `:require` when the project
  has it under `vendor/`.
- Hover shows the documentation that stands in the metadata of a name, as in `(def ^{:doc "..."} limit 10)`. When there
  are several texts, it shows the one that Phel's `doc` shows.
- Hover shows names, signatures and docstrings as they are written. A part like `<key>` was missing, the lines ran
  together, and `\"` kept its backslash. With Ctrl held, the signature `(<= a b)` read `(= a b)`.
- Hover on `json/encode` no longer shows the documentation of `phel.json` when `json` is the alias of another namespace.
- Hover on a function of your own that is named like a core one, such as `update`, shows your documentation. It showed
  the one of `phel.core`.
- The check of the number of arguments uses the function of your file when it has the name of one that `:refer` brings
  in, as Phel does.
- Typing `ma` offers `map` in a file with an alias for `phel.core`, such as `(:require phel.core :as c)`. Completion
  only knew it as `c/map`.
- `set/union` is reported in a file with a plain `(:require clojure.set)`, which Phel does not know as `set`.
- A function of your own is no longer reported as deprecated when it shares its name with a deprecated Phel function and
  is called through an alias, as in `u/to-php-array`, or by a name that `:refer` brings in.
- The warning on a deprecated core function that is called with its namespace, such as `core/to-php-array`, says since
  when and what to use instead, and has the quick-fix.
- Completion no longer offers PHP functions that PHP 8 removed, such as `php/each` and `php/create_function`.
- A correct call to a `deftrace` function of another namespace is no longer reported, and completion and hover show
  its parameters. Calls to a function of another file that has no parameters written yet are no longer reported.
- The arguments of a record and of a type are counted, like those of a struct. Phel rejects `(Person 1 2)` and
  `(Person. 1 2)` for a `(defrecord Person [name])`, and the editor said nothing. Hover, and completion for a record of
  another file, show `(Person name)` where they showed `(Person)`, and the parameter hints name the fields.
- A function whose parameter destructures over several lines, has a bracket in a string default or ends in `*` is
  checked for the right number of arguments. Some correct calls were reported and some wrong ones were not.
- Renaming a parameter or a `let` name changes only the places that read it. It also changed other functions, a
  `(def x)`, a `catch` or a quoted `'x` with the same name.
- Go to declaration and Find Usages on a parameter stay in its function. They also listed the parameters of that name
  in the rest of the file, and definitions that the parameter hides.
- Go to declaration on the second `x` in `(let [x (inc x)] x)` opens the outer `x`, such as the parameter. The same
  holds for the `else` of `if-let` and `if-some`, the first form of `as->` and the start value of a `:reduce`.
- A name that does not exist is reported also when another function in the file has a parameter of that name.
- Safe Delete no longer counts a parameter as a use of the definition that has the same name.
- The names that `#(as-> ...)` and `#(letfn ...)` introduce are no longer reported as unresolved.
- A `/` that stands alone, as in `(apply / numbers)`, was read as one name together with what follows it. The code had
  an error, "Namespace 'apply ' does not exist", and `numbers` was reported as unused.
- Completion in the clauses of an `ns` form no longer offers an option that is there already, such as a second `:as`, or
  one where Phel takes none, such as right after `(:require [phel.string])`. It offers the options again for the next
  namespace of the same clause.
- Completion offers the names of a namespace in the `:refer [...]` of a require written in a vector, as in
  `(:require [phel.string :refer [join]])`, where it offered `:as`. It describes them without HTML tags.
- The Structure view lists the top-level definitions of a file. It left them out, and showed only definitions nested in
  another form. It also knows `defonce`, `defrecord`, `deftype`, `defenum`, `defprotocol`, `defmulti`, `deftrace`,
  `defspec` and `defbench`.
- Completion offers names that the same file defines with `def-`, `defonce`, `deftrace`, `defenum`, `defprotocol`,
  `defrecord`, `deftype` or `defmulti`.
- An unused parameter of a `deftrace` function is reported, and completion no longer offers existing names where its
  parameters are written.
- Completion offers the functions of the namespaces below `phel.schema` and `phel.test` by a name that works:
  `coercer/coerce`, or `c/coerce` with `(:require phel.schema.coercer :as c)`. It wrote `schema.coercer/coerce`, which
  Phel does not know.
- Hover on a definition says what it is, such as "Record Definition", for every form that defines a name. Many of them
  showed only "Definition".
- Accepting the division function `/` in completion no longer adds a broken `(:require phel.)`.
- Completing a name from a namespace of your own that ends in `core`, such as `core/start` of `shop.core`, adds its
  `(:require ...)`. It was missing. A name from one that ends in `php`, such as `render` of `shop.php`, is offered as
  `shop-php/render`, because `php/render` always means a function of PHP.
- An `ns` form that Phel does not run is no longer taken for the file's own: a discarded `#_(ns old.name)`, a quoted
  one, or one inside another form, such as the `` `(ns ~name) `` of a macro. The requires of the real `ns` form were
  missed, so a correct `s/join` was reported.
- Completing `string/join` in a file with `(:require clojure.string)` uses that require, which loads `phel.string`. It
  offered `phel-string/join` instead and added a second require.
- Completion and the import quick-fix add the `(:require ...)` that a call needs also when the `ns` form holds that
  namespace discarded with `#_`. The require was missing.
- Completion in `:refer [...]` offers a name that the list discards with `#_`, and that name no longer makes the next
  one a duplicate.
- The namespace of `(ns #_old.name app.main)` is `app.main`. The plugin took the discarded name.
- Hover no longer shows a string from the value or the body of a definition as its documentation, such as the one of
  `(def greeting "hello")` or `(defn f [x] "text" x)`, nor the string beside an argument, as in `(println x "hi")`. The
  text of `{:doc "..."}` is shown.
- The signature of a `def` is its name, such as `limit`. It was shown as a call, `(limit)`.
- A call by the Clojure name of a required namespace, such as `clojure.string/join` with `(:require phel.string)`, is no
  longer reported, and **Optimize Imports** no longer removes that require.
- A definition whose old name is discarded, `(defn #_old new [x] x)`, defines `new`: go to declaration leads there, and
  its calls are coloured as calls to a function of the file. The plugin took `old`.
- Completion offers the names of a `let` inside `#(...)` and inside a macro's template, and those of the vector after a
  discarded one, as in `(let #_[a 1] [b 2] ...)`.
- `geometry/area` with `(:require app.geometry :as g)` is reported, since only `g/area` and the full name work. It was
  accepted.
- Parameter names and **Parameter Info** work on a call to the division function `/`. They showed nothing.
- A definition with a map such as `{:kind :private :private true}` is private: other files are not offered it.
- A double click on a test in the test results opens it also when its file joins the namespace with `(in-ns ...)`.
- A `let` that hides a parameter is reported in every arity of a function, and no longer when the parameter belongs to
  another arity. Only the first arity was read.
- An unused parameter is reported also in a function with several arities.
- Completion no longer offers existing names for the new name of `(defn #_old ...)`.
- **Extract Function** passes a local that the selection reads before it binds the name again, the outer `x` of
  `(let [x (+ x 1)] x)`. The new function used a name it did not have.
- The methods of a `defstruct`, `defrecord` or `deftype` know its fields: go to declaration, Find Usages, Rename, hover
  and the colours work on them.
- Renaming a parameter of a macro renames it also where the template defines or binds that name, as in
  `` `(def ~name 1) `` and `` `(fn [~x] ~x) ``.
- **Find Usages** and **Rename** call a parameter a parameter and a field a field. They said "function" and "struct".
- Hover says what a function of a `letfn` or a caught exception is, and no longer shows the documentation of a core
  function on a parameter that has the same name.
- A call to a function of the same file has the colour of a function. It had the one of a parameter.
- The signature that **Ctrl** or **Cmd** shows for the name under the mouse is there for `s/join` with
  `(:require phel.string :as s)` too, and no longer for a parameter that has the name of a core function.
- A test run whose report cannot be read says so in the console: `Could not read the test report: ...`. The test
  results stayed empty without a reason.
- An error inside code completion is reported by the IDE, like any other error of a plugin. It was only in the log.
- Cancelling **Reformat Code** stops `phel fmt` and leaves the file as it is. It ran on, and its result was written to
  the file all the same.
- Typing a bracket right before a string, a quote, a keyword or another bracket no longer adds the closing one there:
  typing `(` before `"a"` gave `()"a"`. The same holds in a comment and after `\`, as in `\(`.
- A missing closing bracket can be typed where another one stands, as in `(foo (bar|)`. The caret only moved over the
  one that is there.
- Typing `(` right before a name no longer opens the completion list. It opens with the first letter, as elsewhere.
- Typing `"` after a backslash at the end of a string writes `\"`, and right before a string it starts a new one. The
  caret only moved over the next quote. In a comment one quote is typed, not two.
- Backspace between two quotes deletes both.
- **Settings | Editor | General | Smart Keys** decides about closing brackets and quotes in Phel files too.
- Enter and Smart Enter leave the brackets in a string over several lines alone, and one closing bracket too many no
  longer moves the code below it. Enter in a file that indents with tabs writes tabs.
- Folding was missing while the IDE indexed the project. A folded form could also show a name that is not its own, such
  as the one of a form discarded with `#_` or of a type tag, and a folded arity showed only its first parameter.
- A form that is discarded at the start of a list, as in `(#_when let [x 1] x)`, no longer hides the call behind it. The
  names it introduces were reported as unresolved.
- Names inside a call to a macro of your own that is written as `#(with-it ...)` are no longer reported as unresolved.
- A name used where the binding of the same name does not reach is reported as unresolved: the first `y` in
  `(defn f ([x] y) ([y] y))`, the `x` in the `else` of `(if-let [x (g)] x (h x))`, and the first `b` in `[a b b 1]`.
- A discarded definition, such as `#_(defn old [] 1)`, is no longer offered to other files.
- Completion offered each function and definition of the edited file twice.
- Completion, navigation and the checks kept the definitions of files whose folder was renamed, moved or deleted, and
  did not know those of a copied file or of a new folder. A renamed or moved file was listed twice.
- A private definition is no longer reported as never used when another file of its namespace uses it, or when it is
  quoted.
- Hover on `php/aget`, `php/->` and the other PHP forms of Phel showed a link to php.net that led nowhere.
- A missing bracket is reported as `')' expected`. The message read `PhelTokenType.) expected`.
- One closing bracket too many, as in `(inc 1))`, no longer hides the rest of the file from the editor. The code behind
  it had no completion, no navigation and no inspections. The same holds for a wrong bracket inside a form, as in
  `(a ] b)`, which hid the rest of that form.
- A form that lost its closing bracket ends with the form around it, as in `(def s [:a :b)`, and the message names the
  missing bracket: `']' expected, got ')'`. The rest of the file went into that form. The code in an unclosed `#{` was
  read as plain text.
- A call with a reader conditional in it, as in `(f #?@(:phel [1 2]))`, was reported for a wrong number of arguments. It
  is not counted any more, and neither is a form with a wrong or a missing bracket. A function whose parameters are not
  closed, as in `(defn f [x (g x))`, counted its body as one more parameter, so each call of it was reported. Hover and
  completion show it as `(f ...)`.
- **Splice** in a form with a wrong bracket deleted what stands behind that bracket.

## [1.8.0] - 2026-12-23

### Added

- The error on a `php/->`, `php/::` or `php/new` call comes with a quick-fix that rewrites it: `(php/-> d (format "Y"))`
  becomes `(.format d "Y")`, `(php/:: Foo (make 1))` becomes `(Foo/make 1)`, `(php/:: Foo BAR)` becomes `Foo/BAR` and
  `(php/new Foo 1)` becomes `(new Foo 1)`. A chain is nested from the inside. The bulb shows the result, and **Fix all**
  converts a whole file. It is not offered where the plugin cannot tell what the call means, such as a member name
  computed by a macro.
- **Phel 1.0 syntax.** The plugin reads what the language gained up to 1.0.0:
  - `#:foo{:a 1}` maps, `#!` lines, `_` in numbers other than floats, `.5`, `0X1F` and `0B11`, regexes over several lines, and
    names with `~`, `^` or `'` inside them.
  - `(:refer-clojure :exclude [map])` and `:only` in `ns`: completion offers them, and a hidden core name is reported
    where it is used.
  - `(:use App.DateTime :as Date)` with dotted names and aliases: navigation, unused imports and class references
    follow them.
  - The functions a type defines: `->Person`, `map->Person` and `Person?`, and the methods of `defprotocol` and
    `definterface`. Completion, navigation, find usages, rename and the argument check know them.
  - Names and parameters outside a `defn`: `(fn self [x] ...)`, `letfn`, `as->`, `defmethod`, `are`, `deftrace`, and the
    methods of `deftype`, `defrecord`, `defenum`, `reify`, `extend-type` and `extend-protocol`.
  - `{:my/keys [a]}`, `{:keys [my/a :b]}` and `:reduce` in `for` bind the names Phel binds.
- New inspection **Source the reader rejects**: malformed numbers such as `08` and `1_`, keywords without a name, bad
  escapes, regexes that do not compile, repeated map keys and set elements, a map key without a value, `#inst`,
  `#uuid`, `#regex` and `#php` with a wrong value, `~` outside a quasiquote, `~@` right after a backquote, `#(...)`
  inside `#(...)`, a placeholder above `%255`, and metadata on a keyword or a literal.
- New inspection **Form the compiler refuses**: `recur` with nothing to jump back to or with the wrong number of
  arguments, bindings with a value missing or a name that cannot be bound, `for` without `:in`, `:range`, `:keys` or
  `:pairs`, uneven `cond->` clauses, repeated `case` constants, fields and methods, names defined twice, types whose
  names PHP cannot tell apart, unknown clauses and options in `ns`, `:refer :all`, aliases of two namespaces or classes,
  definitions in another namespace, invalid names after `php/`, and type tags of other languages (`^long`, `^double`,
  `^boolean`), with a quick-fix that writes Phel's name. A tag with a typo (`^strng`) gets a warning and the same
  quick-fix.
- A reader tag that neither Phel nor the project's Phel files define, such as `#money`, gets a warning.
- Completion inside an inner `fn` also offers the parameters of the functions around it.
- `php/PDO::ATTR_ERRMODE`, which Phel 1.0 no longer accepts, is reported with a quick-fix that writes
  `PDO/ATTR_ERRMODE`.
- **Wrong number of args** also checks `if`, `when`, `def`, `quote`, `throw` and the other special forms that take a
  fixed or a minimum number of arguments.

### Changed

- The backslash separator is reported wherever Phel warns about it: in calls, in `:use` and in class names too, not only
  in `ns` and `:require`. It keeps working through Phel 1.x, so it stays a warning with a quick-fix.
- The samples, live templates and completion texts of the plugin use dotted names.
- The plugin now needs an IDE on **2025.3** or later. IDEs on 2024.3, 2025.1 and 2025.2 stay on 1.6.1, the last
  version the Marketplace has for them: Kotlin 2.5 can no longer build for the Kotlin library those IDEs ship.
- The build runs on Kotlin **2.5.0** and Gradle **9.9.4**, and compiles against IntelliJ IDEA 2025.3.6.4.
- Registry refreshed to **Phel 1.0.0**. Documentation links now point at the 1.0.0 sources. New in `core`:
  `boolean-array`, `byte-array`, `char-array`, `ns-name`, `qualified-ident?` and `the-ns`. `into` can be called without
  arguments, and `edn/read-string` takes its options map first.

### Removed

- Support for forms Phel removed: parameter hints and parameter info no longer know the method calls inside `php/->` and
  `php/::`. Both forms, and `php/new`, are reported with a quick-fix. `0o17` is no longer read as an octal number; Phel
  writes `017`.
- The last two deprecated platform API usages the Marketplace reported: the `SafeDeleteProcessorDelegate.findConflicts`
  override and `DaemonCodeAnalyzer.restart(PsiFile)`. Behaviour is unchanged (#338).

### Fixed

- `router/Router`, the interface a custom router implements, is offered by completion and documented on hover, and
  using it is no longer reported as "Cannot resolve function 'Router'" (#350).
- `:refer` knows the names of every standard library namespace. In 20 of them, `phel.walk`, `phel.router` and
  `phel.schema` among them, a valid name was reported as "Cannot resolve" and completion offered none.
- The summary next to a completion no longer stops inside a name or a range: `byte` now reads "in the range -128..127"
  instead of "in the range -128", and `set-var` no longer ends at the `!` of `set!`.
- The bulb shows the result of a quick-fix before you choose it. **Create function**, **Convert to #(...)**, **Convert to
  dot-separated name** and **Swap to binding-first destructuring** showed the code unchanged, and the fixes that
  add, correct or remove an import showed nothing.
- **Cannot resolve symbol** no longer reports method parameters, `letfn` functions, `as->` names, `match` patterns,
  `__DIR__`, `__FILE__`, quoted code, or code in a reader conditional's branch for another language.
- **Wrong number of args** no longer reports the declaration of a method, or a call whose name a `letfn` or a parameter
  redefines.
- An import that only a keyword uses, as in `::s/key`, is no longer reported as unused.
- **Reformat Code** no longer adds a space inside `#"a b"`, which changed the pattern, or after `'`, `@`, `~` and `^`. A
  quoted list is indented like any other.
- A map may hold `#_` and reader conditionals anywhere: `{:a #_1 2}` and `{:a 1 #?(:clj :b)}` are no longer syntax
  errors.
- **Splice** and **Barf** on a quoted list remove or move its bracket. They took the quote for it and left the brackets
  unbalanced.
- Renaming a name bound by `{:keys [user/id]}` keeps `user/`.
- Smart Enter and automatic indentation leave the brackets in a `#!` comment alone.

## [1.7.0] - 2026-12-13

### Changed

- Registry refreshed to **Phel 1.0.0-rc3**. Documentation links now point at the 1.0.0-rc3 sources. `assert` takes
  one or two arguments, so **Wrong number of args** reports a call with three or more, and `http/request-from-globals`
  accepts an optional options map. `declare` is documented as taking any number of names, and `if-not`, `if-let`,
  `if-some` and `defexception` list their two arities. Hover picks up the `json` namespace's notes on keyword and
  symbol namespaces and on `JsonException`, and `defexception`, `defstruct` and `definterface` link to the Phel guide.
- The build runs on Gradle **9.9.3**.

### Removed

- `phel.http_client` is no longer taken for `phel.http-client`, which is how Phel declares it. Requiring the
  underscore spelling is reported as a namespace that does not exist.

### Fixed

- Completion for `phel.http-client` writes its functions as `http-client/get`, or under the require's `:as` alias,
  and accepting one requires `phel.http-client`. It wrote `http_client/get` even under an alias, and required
  `phel.http_client`.

## [1.6.1] - 2026-10-30

### Changed

- The plugin no longer declares an upper IDE bound (`until-build`), so it installs on IntelliJ 2026.3 (263) and later
  releases without a new upload. The Plugin Verifier now also checks 2026.2 and the 2026.3 RC.

### Fixed

- Auto-import in an `in-ns` file, from completion or the **Import** quick fix, adds the require to the namespace's
  `ns` file; it added nothing.
- Completion no longer offers `php/new`, `php/->`, `php/::` or `set-var`, which Phel 0.52 rejects as source (#350).

## [1.6.0] - 2026-10-24

### Added

- **Removed `|(...)` short function** inspection, with a quick fix to `#(...)` (Phel 0.50 dropped `|(...)`).

### Changed

- The build runs on Gradle **9.8.2**; `./gradlew wrapper` no longer downgrades it (#342, #355, #360).
- **Go to definition** follows Phel's resolution order: local, `:refer`'d namespace, current namespace (every file of
  it), then `phel.core`. It no longer jumps to another namespace's namesake or private definition.
- **Find Usages, Rename and Safe Delete** search only the definition's namespace and the namespaces that require it.
- **Unresolved symbol** reports a bare use of another namespace's private definition, as the compiler does.
- **Wrong number of args**, parameter hints and parameter info also cover private functions, the namespace's other
  files and qualified stdlib calls such as `(s/join ...)`.

### Performance

- **Unresolved symbol** resolves a name only when nothing cheaper accounts for it: one file from ~11.6 s to ~0.4 s.
- Name resolution keeps per-file caches across edits to other files: resolving a whole file from ~32 s to ~0.8 s.
- Cross-file lookups use a cached map of each namespace's files: from ~735 ms to ~3 ms.
- Resolving a definition no longer walks its whole file: from ~170 ms to ~15 ms.

### Fixed

- **Safe Delete** no longer deletes a function still called by full name, from another file, or in a way the plugin
  cannot follow.
- **Hover** shows the documentation of a `:refer`'d name.
- `(:require ...)` clauses are read as the compiler reads them: vector specs, `:as` and `:refer` in any order, `#_`.
- Namespaces that end alike, such as `app.util` and `lib.util`, are no longer mixed up by refers, aliased calls,
  arity checks, hover or completion.
- A project namespace such as `app.string` is no longer taken for `phel.string`.
- A fully qualified call such as `(app.util/f)` is no longer reported as a namespace that does not exist.
- A `:refer` is checked against its own spec, in a clause of several specs and in a vector spec.
- **Unused import** and **Optimize Imports** credit each use to the require it belongs to, full-name calls included.
- Completion no longer offers a stdlib name under a qualifier a project namespace has taken; it requires the stdlib
  under its own alias, `phel-string/`, instead.
- Stdlib calls by full name, or through the alias of a subnamespace such as `phel.schema.coercer`, are checked and
  documented.
- **Wrong number of args** checks a bare call against the function the compiler would call, not a namesake elsewhere.
- A type tag in a parameter vector is no longer counted as a parameter.
- A function held by a `def`, or a `defn` with no parameters written yet, is no longer checked as taking none.
- A method inside `php/->` or `php/::` is no longer checked as the Phel function it is spelled like.
- `in-ns` files are indexed, and use their namespace's requires, refers and `:use` classes.

## [1.5.0] - 2026-10-08

### Changed

- Registry refreshed to **Phel 0.54.0**. Documentation links now point at the 0.54.0 sources. Completion, hover and
  arity checking know 22 new names: `with-out-str`, `subs`, `list*`, `qualified-keyword?`, `qualified-symbol?`, `hash`,
  `comparator`, `load-string`, `pcalls`, `pvalues`, `inst?`, `halt-when`, `ensure-reduced`, `partitionv`,
  `partitionv-all`, `replace`, `protocol-class-impl`, `protocol-fallback-impl`, `repl/find-doc`, `test/thrown?`,
  `test/thrown-with-msg?` and `test/output?`. `map-indexed`, `partition-by` and `partition-all` gain the transducer
  arity, and `def-` takes the same arguments as `def`. No symbol was removed.

## [1.4.0] - 2026-09-24

### Added

- **Completion after `^`** offers what a type tag can name: Phel's short value tags, each with the class it stands
  for, PHP types, and the classes the namespace imports with `(:use ...)`. It completes one member at a time, so
  `^?vec` becomes `^?vector` and `^map|nu` becomes `^map|null`. Completion used to stay silent there, since a tag
  usually sits in a parameter vector or on a binding, where completion is switched off while a name is typed.

### Changed

- The `Wrapper` task's `gradleVersion` is back in step with the 9.7.1 wrapper. Dependabot bumps only
  `gradle-wrapper.properties`, so the task had stayed on 9.7.0 and `./gradlew wrapper` would have downgraded the
  project again (#328, #337).
- Registry refreshed to **Phel 0.53.0**. Documentation links now point at the 0.53.0 sources, and the `transient`
  hover carries the new docstring: a transient pays off after about eight writes on a map. No stdlib symbol was
  added, removed or deprecated in 0.53.0 (#339).

### Fixed

- The **Unresolved symbol** inspection no longer reports a type tag. The symbol after `^` names a type, not a var,
  so `(defn f [^string s] ...)` was reported as `Cannot resolve symbol 'string'`. Phel 0.53.0 made this more
  common: it added short tags for its own values (`^map`, `^vector`, `^set`, `^list`, `^keyword`, `^symbol`,
  `^atom`) and nullable spellings of each, `^?map` and `^map|null`, which name no function at all (phel-lang #3319, #339).
- The rest of the editor reads a type tag as a type too. All seven short tags are also core function names, so
  `^map` in `(defn f [^map m] ...)` was treated as the `map` function everywhere but that inspection:
  - it is highlighted as metadata, the colour of its `^`, instead of as a function call;
  - hover describes the type (`^map` names `Phel\Lang\Collections\Map\PersistentMapInterface`, `^?int` a nullable
    PHP type) instead of showing the `map` function's documentation, and Ctrl-hover no longer shows its signature;
  - go to declaration no longer lands on `phel\core/map` or on a local called `map`. With the PHP plugin installed it
    opens the class the tag names: the interface Phel backs `^map` with, the class `(:use ...)` imports for
    `^DateTime`, or a dotted `^Foo.Bar` as written, for each member of `^?map` or `^map|null` too. Only a rooted
    `^\DateTime` navigated before;
  - Find Usages, rename and safe delete of a definition or binding called `map` leave `^map` alone; rename used to
    rewrite the tag as well;
  - a binding, parameter or private definition that only a tag of the same name mentions is now reported as unused,
    and Extract Function no longer turns such a tag into a parameter of the new function.
- A tag on a definition's name, as in upstream's own `(defn ^string shout [^string message] ...)`, is no longer read
  as the name. `(shout ...)` did not resolve, renaming `shout` missed its calls, and the structure view and folding
  showed `string`. Worse, one `(defn ^map build ...)` made every `(map ...)` call in the project resolve to that tag.

## [1.3.0] - 2026-09-21

### Added

- Destructuring patterns are now modelled. A name bound by a vector pattern (`[a b & rest]`) or a map pattern
  (`{n :name}`, `{:keys [a]}`, `{:strs [b]}`, `{:syms [c]}`, `:as`) resolves, completes, highlights and is reported
  unused or shadowed exactly like a plain binding, in `let`-like forms and in parameter vectors alike, at
  any nesting depth. Map patterns are read in the Clojure order Phel 0.51.0 adopted (phel-lang #3115): the left side
  of a pair is the binding and the right side is the lookup key, with `:or` binding nothing. Before this the
  resolver took the first symbol it found inside an entry, so `[a b]` resolved only `a` and a map pattern resolved
  whichever symbol came first in the text.
- A **Deprecated key-first map destructuring** inspection flags pairs still written key-first, `{:name n}`, which
  Phel 0.51.0 deprecated in favour of `{n :name}` and has announced for removal. The quick fix swaps the two halves.
  A pair that binds on both sides, `{k v}`, is reported as a weak warning with no fix, since the compiler reads it
  key-first and a swap would silently change which side is looked up. Ordinary map literals, `:or` maps and the
  `:keys`/`:strs`/`:syms`/`:as` directives are never reported.

### Changed

- Registry refreshed to **Phel 0.52.0**. Documentation links now point at the 0.52.0 sources, and the 0.51.0 test
  additions (`test/skip!`, `test/focused-run?`, `test/*event-hook*`) and `ai/*sleep-fn*` complete and hover.
- `to-php-array` is reported deprecated again, with a quick fix to `to-array`: Phel 0.51.0 deprecated it, and the
  regenerated registry carries that metadata. It is the only deprecated stdlib symbol in 0.52.0.
- The colour-settings demo text writes its destructuring binding-first and constructs its exception the Clojure
  way, so the sample no longer showcases a deprecated pattern order or a form Phel 0.52.0 rejects.
- The **Superseded interop or var form** inspection now reports a removal rather than a deprecation. Phel 0.52.0
  stopped accepting `php/new`, `php/->`, `php/::` and `set-var` as source: writing one is a `PHEL012` error, not
  something `--warn-deprecations` decides whether to mention. The message names the code and the release, and the
  inspection moves from `WARNING` to `ERROR`: it reports a file that does not compile, so it should not render weaker
  than the arity inspection, which reports a runtime failure. The Settings description is rewritten to match.
  All four remain the target the Clojure-style shorthands expand to, so they stay in the registry and in completion.

## [1.2.0] - 2026-08-14

### Added

- The `bench` namespace (`defbench`, `run-benchmarks`) now completes and hovers. It shipped in Phel 0.50.0 but was
  missing from the registry's namespace config, so the generator skipped it with a warning on every run (#321).
- PHP superglobals (`php/$_SERVER`, `php/$_GET`, …) now appear in completion and hover, matching what Phel's own LSP
  and REPL gained in 0.50.0. They are variables rather than functions, so no generator can derive them from the PHP
  docs and the list is maintained by hand (#321).
- A **Superseded interop or var form** inspection flags the source spellings Phel 0.50.0 deprecated: `php/new`,
  `php/->`, `php/::` and `set-var`, each reported with the Clojure-style spelling to write instead. The rest of the
  `php/` family is untouched, since each of those reaches a PHP capability Phel has no other word for (#321).

### Changed

- Registry refreshed to **Phel 0.50.0**. Documentation links now point at the 0.50.0 sources and multi-arity
  signatures are shown one arity per line instead of collapsed into an `& [...]` tail (#321).
- Phel 0.50.0 removed every deprecated function from the language, so no stdlib symbol is reported as deprecated any
  more. The deprecated-function inspection, annotator and quick fix are unchanged and will light up again the next
  time Phel deprecates something (#321).

### Fixed

- Arity checking is no longer suppressed for calls containing a bare `|`. That accommodated the `|(...)` short fn,
  which Phel 0.50.0 removed; `(some |(> % 10) coll)` is now correctly reported as a wrong-arity call rather than
  silently skipped (#321).
- `$`-prefixed names are checked by the unresolved-symbol inspection again. Only bare `$` is still meaningful, as the
  return value inside an `fn` `:post` condition; `$1` was a `|(...)` parameter and is now an ordinary symbol (#321).
- The two platform APIs scheduled for removal are gone, so the plugin keeps working on IDEs that drop them:
  `TextFieldWithBrowseButton.addBrowseFolderListener` in the run-configuration editors, and the
  `RunLineMarkerContributor.Info` constructor behind the run gutter icons. Behaviour is unchanged. Two further
  Marketplace reports stay for now — the `SafeDeleteProcessorDelegate.findConflicts` override, which is *abstract* on
  2024.3 and deprecated on 2025.2+, and `DaemonCodeAnalyzer.restart(PsiFile)`, whose replacement does not exist below
  2026.1. Both clear once the supported floor rises above 2024.3 (#325).
- The Gradle wrapper upgrade to 9.7.0 is complete. `distributionUrl` had been bumped without the matching
  `gradle-wrapper.jar`, so the committed bootstrap jar was still the 9.6.1 one. The `Wrapper` task's `gradleVersion`
  is also back in step with the wrapper — dependabot bumps only the properties file, so it had been left on 9.3.0 and
  `./gradlew wrapper` would have quietly downgraded the project by six minor versions (#324, #326).

## [1.1.0] - 2026-07-25

### Fixed

- Reformat Code no longer fails with `env: php: No such file or directory` on macOS. The formatter now runs with the
  login shell's environment, and gains a 30-second timeout so a hung `phel` cannot block the editor (#257).
- Pressing Enter after a closed form now returns to the right column: `(print "hello"))` starts the next line at
  column zero, and closing one of two forms dedents by a single level (#258).
- Completion works again in `do`, `try`, `throw` and `recur` bodies, and on the value half of a `let` or `loop`
  binding (#254).
- Completion no longer suggests existing names while you are naming a new `def`, `defn` or `defmacro` (#254).
- Completion no longer offers names discarded by `#_` (#254).
- Completion is suppressed where only a binding or parameter vector can follow, as in `(let …)` and `(fn …)` (#254).
- Go to Definition no longer jumps to an arbitrary usage inside `do`, `try`, `when` or a threading macro (#254).
- `defonce` definitions now resolve (#254).
- `if-some`, `when-some`, `if-let`, `when-let`, `foreach`, `dofor` and `doseq` bindings now resolve, appear in
  completion, and are covered by the binding inspections and parameter hints (#254, #256).
- `defonce`, `defenum`, `defprotocol`, `defrecord`, `deftype` and `defmulti` now appear in cross-file completion and
  navigation, fold correctly, and are named in the structure view and Find Usages (#254).
- Parameters of a `defn` documented with a metadata map containing a vector, such as `{:see-also ["assoc"]}`, are
  recognised again: they are highlighted, resolve, and can be renamed (#255).
- Hovering a recursive call, or a call to a function defined earlier in the same file, shows that function's signature
  and docstring instead of "Function Argument" (#261).

### Added

- A **run configuration** for Phel files. Right-click a `.phel` file, or use the Run icon in the gutter beside its
  `(ns …)` form, to run it through the project's `phel` binary. The binary is found the same way the formatter finds
  it (`./bin/phel`, then `./vendor/bin/phel`) and runs with the login shell's environment, so a Homebrew, Herd, asdf
  or mise `php` is on its `PATH` even when the IDE was started from Dock or Spotlight (#263).
- **Test files now run into the test tree.** Opening a file whose `ns` requires `phel\test` and using the gutter icon,
  the context menu or Run Anything runs `phel test` on it, so results arrive as a green or red bar instead of plain
  console output. Ordinary `.phel` files still run through `phel run` and its console. Detection is based on the
  `phel\test` require rather than on `phel-config.php`, so it works for a test file kept outside the configured test
  directories, and both the `phel.test` and `phel\test` spellings are recognised.
- **Run a single test** from the gutter icon beside any `deftest`. The test is selected with an anchored pattern, so
  running `void-tags` cannot also pull in `void-tags-ignore-content`, which a plain name filter would.
- A **REPL** run configuration, launching `phel repl` in the Run console, which accepts typed input and forwards it
  to the process (#263).
- A **test** run configuration, running `phel test` over the whole suite or over named paths, into a real test tree
  with pass/fail status, durations and failure details. Built from the `junit-xml` reporter, which is written
  alongside the normal console output and read when the run finishes (#263). The tree shows one node per `deftest`:
  that reporter emits an entry per `is` form, so the entries of a test are folded into a single node that fails when
  any of its assertions does and lists every failing form in its details.
- **Go to Symbol** (Navigate > Symbol) now finds Phel definitions. The project symbol index that already backed
  completion and arity resolution simply had no route into the platform's name popups; definitions are listed with
  their namespace, so two functions sharing a name can be told apart, and choosing one jumps to the name itself
  rather than the top of the file (#264).
- **Breadcrumbs** above the editor, showing the trail of enclosing forms — `defn greet > let > when`. Only forms that
  establish context are shown, so the trail does not simply mirror parenthesis depth (#264).
- A **built-in formatter**, used when the project has no `phel` binary. Reformat Code, format-on-paste and
  reindent-selection now work before `composer install`, in a scratch file, or where the binary is not on one of the
  searched paths. `phel format` stays the preferred path and still wins whenever it is available; the built-in one
  indents two spaces per level, matching what pressing Enter already does (#265).
- A **Code Style page** for Phel (Settings > Editor > Code Style > Phel), covering indentation and blank lines:
  how many consecutive blank lines to keep, and how many to force between top-level forms. Only options the
  formatter actually honours are shown (#265).
- An **Unresolved symbol** inspection, reporting a name that exists nowhere in scope. Phel raises
  `PHEL001 Cannot resolve symbol` for these, so the code does not compile (#256, #259).
- A **Create function** quick fix on that inspection. Where the missing name is being called, it writes a `defn` above
  the calling form, taking its parameter names from the call's arguments — `(greet user count)` gives
  `(defn greet [user count] )` (#259).
- An **Unused private definition** inspection, reporting a `defn-` / `def-` / `^:private` definition that nothing in
  its own file references. Only private definitions are reported: a public one may be called from any namespace, so
  its own file cannot tell (#266).
- An **Unused function parameter** inspection, covering `defn`, `defn-`, `fn`, `defmacro` and `defmacro-`. Names
  starting with `_` or `&` are never reported (#266).
- **Default keyboard shortcuts for the nine paredit actions**, which previously shipped reachable only through the
  menu. All are two-stroke, under a shared `Ctrl+Alt+Shift+P` prefix: `S` / `B` slurp and barf forward, `Shift+S` /
  `Shift+B` backward, `W` / `V` / `M` wrap in `( )` / `[ ]` / `{ }`, `U` splice, `R` raise (#267).
- **Move Element Left/Right** (`Ctrl+Alt+Shift+Left/Right`) over the forms inside a list, vector, map or set, for
  reordering arguments and map entries (#267).
- **Surround With** (`Ctrl+Alt+T`) for wrapping a selection of whole forms in `( )`, `[ ]` or `{ }`. Unlike the
  paredit wrap actions, which take the single form at the caret, this works across a multi-form selection (#267).
- **Live templates** for eleven forms: `defn-`, `defmacro`, `ns`, `deftest`, `when`, `when-let`, `loop`, `cond`,
  `case`, `try` and `foreach`. They appear under Settings > Editor > Live Templates > Phel, expand with Tab, and can
  be edited or extended. The six abbreviations completion already offers (`()`, `defn`, `def`, `let`, `if`, `fn`) are
  deliberately not redefined, so no name produces two differently-behaving entries (#268).
- **Spellchecking** of string literals, including docstrings, and line comments. Symbols are not checked: in a Lisp
  nearly every token is one, and checking them would underline most of a file (#268).

### Changed

- The **unused-import** warning is now a switchable inspection (Settings > Editor > Inspections > Phel > Unused
  import) instead of a fixed annotation, so it can be disabled or re-levelled. What it reports is unchanged, including
  its silence on `:refer` imports and on the duplicated copy of an import already reported as a duplicate (#266).
- The `phel` binary is now also looked up on the login shell's `PATH`, after `./bin/phel` and `./vendor/bin/phel`. A
  project-local binary still wins, so a version pinned through Composer is never overridden by a global install
  (#265).
- Completion now offers only what a position can hold. Macros and special forms are no longer suggested as arguments,
  where they cannot appear; functions still are, and threading macros are exempt. In head position, definition forms
  no longer outrank every function (#260).
- Large internal refactor: the biggest classes were split into focused collaborators, the longest function dropping
  from 100 to 43 lines, and the definition-form vocabulary that navigation, folding, indexing and the structure view
  had each copied is now a single set (#254).

## [1.0.0] - 2026-07-24

### Added

- `trace` namespace support; registry refreshed to **Phel 0.49.0**.
- `CODE_OF_CONDUCT.md` (Contributor Covenant 2.1), linked from the README and `CONTRIBUTING.md` (#229).
- The standard-library documentation popup now shows a deprecation notice with the suggested replacement, kept
  consistent with the deprecated-function inspection (#230).
- Completion and hover documentation for native PHP functions called through `php/` (e.g. `(php/strlen s)`,
  `(php/array_map f xs)`) — the core-extension built-ins, generated from the official PHP documentation
  (`php/doc-en`) and each linking to its php.net page (#240).

### Fixed

- Multi-arity standard-library signatures now render one arity per line in the documentation popup, matching the
  project-symbol popup (#231).
- `#_` form comments are resolved over the PSI instead of a text regex, so discarded forms no longer shift argument
  positions.
- Project symbol index build is now cancellable and deadlock-safe, and VFS-triggered parsing is moved off the EDT and
  scoped to the project.
- Private definitions are detected from metadata rather than body text.

### Changed

- The build keeps the Kotlin stdlib, gson and the registry generator out of the distribution jar.
- CI enforces the plugin project-configuration check and uploads real Kover coverage to Codecov.
- Gradle configuration cache enabled: removed the configuration-time `System.setProperty` /
  `settingsEvaluated` deprecation-suppression side effects (folded into `gradle.properties`), made the
  change-notes provider cache-safe, and pinned the lexer to generate before the parser so its purge no
  longer races the parser's generated PSI output (#228).
- Issue templates migrated to GitHub issue forms, with a `config.yml` routing support questions to the Phel and
  IntelliJ Platform docs (#227).

## [0.5.3] - 2026-07-16

- Registry refreshed to **Phel 0.48.0**.
- Broad internal cleanup: stronger types, broken import cycles, consolidated PSI-walking logic.

## [0.5.2] - 2026-07-15

### Fixed

- Local completions are no longer dropped in large files.
- Explicit completion invocation respects the namespace prefix.

### Changed

- Large architectural refactor: every module now exposes its entry point at its root; oversized classes (
  `PhelReference`, `PhelSymbolAnalyzer`, the PHP reflection layer, ns-clause analysis) were split into focused
  collaborators, enforced by a new module-boundary architecture test.

## [0.5.1] - 2026-06-25

### Added

- Lexer support for namespaced tagged literals.
- Registry refreshed.

## [0.5.0] - 2026-06-13

### Performance

- Wide performance pass across highlighting and analysis: per-file caching of the `(ns …)`declaration, `(:require …)`/
  `(:use …)` clauses, alias maps, referred symbols, used classes and local function names; map-based token
  classification; lazy API-doc rendering; and fast paths that skip anon-function and form-comment work when the file
  contains no `#(` or `#_`.

### Fixed

- Eliminated arity-mismatch false positives for variadic, multi-arity and short-function calls.
- Arity mismatch, inlay parameter hints and let-binding inspections now fire for `PhelAccess`-wrapped heads; `when-let`
  bindings resolve in reference resolution.
- Symbol-index map updates are now atomic.
- Registry refreshed to **Phel 0.42.0**.

## [0.4.5] - 2026-06-05

- Go-to-definition from `(:use …)` PHP classes.

## [0.4.4] - 2026-06-05

### Added

- Navigate from `load` / `require` forms to their target files.

### Fixed

- PHP interop operators `php/^`, `php/~`, `php/@` are lexed as single symbols.
- Cleared the deprecated- and experimental-API Marketplace warnings.

## [0.4.3] - 2026-05-25

### Added

- Recognise PHP interop shorthands and resolve classes brought in via `(:use …)`.

### Fixed

- Function parameters are no longer mis-marked as functions when they share a name with a Phel standard-library
  function.

## [0.4.2] - 2026-05-21

### Added

- Rename refactoring.
- Inlay parameter hints.
- Arity-mismatch and unused/shadowed let-binding inspections.

### Fixed

- Resolved `:refer` import warnings.

## [0.4.1] - 2026-05-20

- Updated for Phel 0.35.0–0.39.0, plus platform and dependency updates.

## [0.4.0] - 2026-05-11

### Added

- Recognise multi-arity `defn`/`fn` parameter vectors.
- Surface the `defn` docstring on hover instead of only the category label; resolve hover docs for symbols imported via
  `:refer`.
- Paredit structural-editing actions.
- Structure view for top-level Phel forms.
- Reformat Code integration with `./bin/phel fmt`.
- Registry updated to **Phel 0.36.0**.

## [0.3.6] - 2026-04-21

- Syntax and registry updated to **Phel 0.34.1**.

## [0.3.5] - 2026-04-18

- Syntax support updated for Phel 0.3.3; added `CONTRIBUTING.md` and `RELEASE.md`.

## [0.3.4] - 2026-04-13

- Syntax support updated for Phel 0.3.2.

## [0.3.3] - 2026-04-13

- Registry refreshed.

## [0.3.2] - 2026-04-08

### Added

- Suggest `require`, `require-file`, `use` and `refer` inside the `ns` form (#84).
- Registry updated to **Phel 0.31.0**.

## [0.3.0] - 2026-02-01

### Added

- Symbol completion, namespace validation and Go to Definition.
- Automatic namespace import when a function belongs to another namespace.
- Documentation on hover for aliased and `:refer`-imported functions.
- Visual deprecation warning on deprecated functions.
- Completion results sorted by priority.

### Fixed

- Grey out unused namespaces; correct the color for `:refer` keys.

## [0.2.4] - 2026-01-25

### Added

- `updatePhelRegistry` command to regenerate the function registry from the official Phel API.

## [0.2.3] - 2025-12-12

### Fixed

- Slash-symbol handling, including `::` for `php/::`.

### Changed

- Renamed the `DataFunction` model to `PhelFunction`.

## [0.2.2] - 2025-12-09

- Reformatted the documentation popup.

## [0.2.1] - 2025-12-08

- Compatibility with IntelliJ 2025.3.

## [0.2.0] - 2025-11-15

### Added

- Documentation module: quick-documentation popups for standard-library functions.

### Fixed

- Parenthesis-position and short-set `#{}` highlighting.

## [0.1.10] - 2025-11-04

### Added

- GitHub Actions CI (build, test and plugin-verification jobs) and a "Build Distribution" run configuration.

### Fixed

- Invalid-namespace handling.

### Changed

- Large internal modularization of the editor, language and syntax packages; renamed the file type to "Phel File".

## [0.1.9] - 2025-09-27

- Show completion suggestions only where they make sense; refactored the actions module.

## [0.1.8] - 2025-09-24

### Added

- "Phel File" entry in the New-file context menu.

### Fixed

- Stop rendering raw HTML in completion suggestions.

## [0.1.6] - 2025-09-21

- Refined syntax colors and plugin description; silenced warning logs.

## [0.1.5] - 2025-09-20

### Added

- Completion of user-defined function names.

## [0.1.4] - 2025-09-20

### Added

- Code folding.
- Multi-line comment support.
- Richer semantic coloring, including set literals `#{}` and namespaced constructions (`QUALIFIED_SYMBOL` token).

## [0.1.3] - 2025-09-14

### Added

- Auto-completion of the `{` character.

### Changed

- Migrated the plugin sources from Java to Kotlin.

## [0.1.2] - 2025-09-12

- Compatibility bump: build target moved from 242 to 252.

## [0.1.0] - 2025-09-12

The first public release. Core language support for `.phel` files:

### Added

- File type, JFlex lexer and Grammar-Kit parser/PSI for the Phel language.
- Syntax highlighting.
- Code completion, with `namespace/function` matching.
- Reference resolution and symbol navigation.
- `;` line comments and `#_` form-comment tokens.
- Auto-closing brackets and a comment shortcut.
