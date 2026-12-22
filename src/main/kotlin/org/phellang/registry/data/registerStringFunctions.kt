package org.phellang.registry.data

import org.phellang.registry.CompletionInfo
import org.phellang.registry.DocumentationInfo
import org.phellang.registry.DocumentationLinks
import org.phellang.registry.DeprecationInfo
import org.phellang.registry.PhelFunction

import org.phellang.registry.PhelCompletionPriority

internal fun registerStringFunctions(): List<PhelFunction> = listOf(
    PhelFunction(
        namespace = "string",
        name = "string/blank?",
        signature = "(blank? s)",
        completion = CompletionInfo(
            tailText = "True if s is nil, empty, or contains only whitespace",
            priority = PhelCompletionPriority.PREDICATE_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
True if s is nil, empty, or contains only whitespace. Non-breaking separators (<code>U+00A0</code>, <code>U+2007</code>, <code>U+202F</code>) are not treated as whitespace.
""",
            example = "(blank? \"   \") ; =&gt; true",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/string.phel#L495",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "string",
        name = "string/capitalize",
        signature = "(capitalize s)",
        completion = CompletionInfo(
            tailText = "Converts first character to upper-case and all other characters to lower-case",
            priority = PhelCompletionPriority.STRING_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = "Converts first character to upper-case and all other characters to lower-case.",
            example = "(capitalize \"hELLO wORLD\") ; =&gt; \"Hello world\"",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/string.phel#L441",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "string",
        name = "string/chars",
        signature = "(chars s)",
        completion = CompletionInfo(
            tailText = "Returns a vector of characters from string s",
            priority = PhelCompletionPriority.STRING_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Returns a vector of characters from string s.<br /><br />
This is a convenience function for converting strings to character sequences. Properly handles multibyte UTF-8 characters.
""",
            example = "(chars \"hello\") ; =&gt; [\"h\" \"e\" \"l\" \"l\" \"o\"]",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/string.phel#L101",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "string",
        name = "string/contains?",
        signature = "(contains? s substr)",
        completion = CompletionInfo(
            tailText = "True if s contains substr",
            priority = PhelCompletionPriority.PREDICATE_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
True if s contains substr. Synonym for <code>includes?</code>.
""",
            example = "(contains? \"hello world\" \"lo wo\") ; =&gt; true",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/string.phel#L544",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "string",
        name = "string/ends-with?",
        signature = "(ends-with? s substr)",
        completion = CompletionInfo(
            tailText = "True if s ends with substr",
            priority = PhelCompletionPriority.PREDICATE_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = "True if s ends with substr.",
            example = "(ends-with? \"hello world\" \"world\") ; =&gt; true",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/string.phel#L527",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "string",
        name = "string/escape",
        signature = "(escape s cmap)",
        completion = CompletionInfo(
            tailText = "Returns a new string with each character escaped according to cmap",
            priority = PhelCompletionPriority.STRING_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = "Returns a new string with each character escaped according to cmap.",
            example = "(escape \"hello\" {\"h\" \"H\" \"o\" \"O\"}) ; =&gt; \"HellO\"",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/string.phel#L562",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "string",
        name = "string/includes?",
        signature = "(includes? s substr)",
        completion = CompletionInfo(
            tailText = "True if s includes substr",
            priority = PhelCompletionPriority.PREDICATE_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = "True if s includes substr.",
            example = "(includes? \"hello world\" \"world\") ; =&gt; true",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/string.phel#L535",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "string",
        name = "string/index-of",
        signature = "(index-of s value)\n(index-of s value from-index)",
        completion = CompletionInfo(
            tailText = "Returns the index of the first occurrence of value in s, or nil if not found",
            priority = PhelCompletionPriority.STRING_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Returns the index of the first occurrence of value in s, or nil if not found. The optional from-index sets where the search begins; a negative from-index counts back from the end of s.
""",
            example = "(index-of \"hello world\" \"world\") ; =&gt; 6",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/string.phel#L590",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "string",
        name = "string/join",
        signature = "(join coll)\n(join separator coll)",
        completion = CompletionInfo(
            tailText = "Joins the elements of coll with an optional separator",
            priority = PhelCompletionPriority.STRING_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Joins the elements of coll with an optional separator. Booleans print as true and false, and nil contributes an empty string.
""",
            example = "(join \", \" [\"apple\" \"banana\" \"cherry\"]) ; =&gt; \"apple, banana, cherry\"",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/string.phel#L111",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "string",
        name = "string/last-index-of",
        signature = "(last-index-of s value)\n(last-index-of s value from-index)",
        completion = CompletionInfo(
            tailText = "Returns the index of the last occurrence of value in s, or nil if not found",
            priority = PhelCompletionPriority.STRING_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Returns the index of the last occurrence of value in s, or nil if not found. The optional from-index sets the last allowed starting index; a negative from-index counts back from the end of s.
""",
            example = "(last-index-of \"hello world world\" \"world\") ; =&gt; 12",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/string.phel#L610",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "string",
        name = "string/lower-case",
        signature = "(lower-case s)",
        completion = CompletionInfo(
            tailText = "Converts string to all lower-case",
            priority = PhelCompletionPriority.STRING_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = "Converts string to all lower-case.",
            example = "(lower-case \"HELLO World\") ; =&gt; \"hello world\"",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/string.phel#L451",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "string",
        name = "string/pad-both",
        signature = "(pad-both s len)\n(pad-both s len pad-str)",
        completion = CompletionInfo(
            tailText = "Returns a string padded on both sides to length len, counted in characters",
            priority = PhelCompletionPriority.STRING_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = "Returns a string padded on both sides to length len, counted in characters.",
            example = "(pad-both \"hello\" 11) ; =&gt; \"   hello   \"",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/string.phel#L656",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "string",
        name = "string/pad-left",
        signature = "(pad-left s len)\n(pad-left s len pad-str)",
        completion = CompletionInfo(
            tailText = "Returns a string padded on the left side to length len, counted in characters",
            priority = PhelCompletionPriority.STRING_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = "Returns a string padded on the left side to length len, counted in characters.",
            example = "(pad-left \"hello\" 10) ; =&gt; \"     hello\"",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/string.phel#L644",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "string",
        name = "string/pad-right",
        signature = "(pad-right s len)\n(pad-right s len pad-str)",
        completion = CompletionInfo(
            tailText = "Returns a string padded on the right side to length len, counted in characters",
            priority = PhelCompletionPriority.STRING_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = "Returns a string padded on the right side to length len, counted in characters.",
            example = "(pad-right \"hello\" 10) ; =&gt; \"hello     \"",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/string.phel#L650",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "string",
        name = "string/re-quote-replacement",
        signature = "(re-quote-replacement replacement)",
        completion = CompletionInfo(
            tailText = "Escapes special characters in a replacement string for literal use",
            priority = PhelCompletionPriority.STRING_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = "Escapes special characters in a replacement string for literal use.",
            example = "(re-quote-replacement \"\$1.00\") ; =&gt; \"\\\$1.00\"",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/string.phel#L555",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "string",
        name = "string/repeat",
        signature = "(repeat s n)",
        completion = CompletionInfo(
            tailText = "Returns a string containing n copies of s",
            priority = PhelCompletionPriority.STRING_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = "Returns a string containing n copies of s.",
            example = "(repeat \"ha\" 3) ; =&gt; \"hahaha\"",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/string.phel#L143",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "string",
        name = "string/replace",
        signature = "(replace s match replacement)",
        completion = CompletionInfo(
            tailText = "Replaces all instances of match with replacement in s",
            priority = PhelCompletionPriority.STRING_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Replaces all instances of match with replacement in s. Plain string matches<br />
  are literal. Use a regex literal or a slash-delimited string such as <code>"/a/"</code> or<br />
  <code>"/a/u"</code> for a regular-expression match. A function<br />
  replacement receives each match and its groups as arguments. A map, set,<br />
  keyword or other callable value is called with each match, or with the vector<br />
  of the match and its groups, as in Clojure.
""",
            example = "(replace \"hello world\" \"world\" \"there\") ; =&gt; \"hello there\"",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/string.phel#L385",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "string",
        name = "string/replace-first",
        signature = "(replace-first s match replacement)",
        completion = CompletionInfo(
            tailText = "Replaces the first instance of match with replacement in s",
            priority = PhelCompletionPriority.STRING_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Replaces the first instance of match with replacement in s. Plain string<br />
  matches are literal. Use a regex literal or a slash-delimited string such as <code>"/a/"</code> or<br />
  <code>"/a/u"</code> for a regular-expression match. A function<br />
  replacement receives the match and its groups as arguments. A map, set,<br />
  keyword or other callable value is called with the match, or with the vector<br />
  of the match and its groups, as in Clojure.
""",
            example = "(replace-first \"hello world world\" \"world\" \"there\") ; =&gt; \"hello there world\"",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/string.phel#L407",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "string",
        name = "string/reverse",
        signature = "(reverse s)",
        completion = CompletionInfo(
            tailText = "Returns s with its characters reversed",
            priority = PhelCompletionPriority.STRING_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = "Returns s with its characters reversed.",
            example = "(reverse \"hello\") ; =&gt; \"olleh\"",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/string.phel#L132",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "string",
        name = "string/split",
        signature = "(split s re)\n(split s re limit)",
        completion = CompletionInfo(
            tailText = "Splits string on a regular expression, returning a vector of parts",
            priority = PhelCompletionPriority.STRING_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Splits string on a regular expression, returning a vector of parts. Without a <code>limit</code>, or with 0, trailing empty strings are dropped. A positive <code>limit</code> returns at most that many parts, and a negative one keeps trailing empty strings.
""",
            example = "(split \"hello world foo bar\" #\"\\s+\") ; =&gt; [\"hello\" \"world\" \"foo\" \"bar\"]",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/string.phel#L84",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "string",
        name = "string/split-lines",
        signature = "(split-lines s)",
        completion = CompletionInfo(
            tailText = "Splits s on \\n or \\r\\n",
            priority = PhelCompletionPriority.STRING_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = "Splits s on \\n or \\r\\n. Trailing empty lines are not returned.",
            example = "(split-lines \"hello\\nworld\\ntest\") ; =&gt; [\"hello\" \"world\" \"test\"]",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/string.phel#L632",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "string",
        name = "string/starts-with?",
        signature = "(starts-with? s substr)",
        completion = CompletionInfo(
            tailText = "True if s starts with substr",
            priority = PhelCompletionPriority.PREDICATE_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = "True if s starts with substr.",
            example = "(starts-with? \"hello world\" \"hello\") ; =&gt; true",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/string.phel#L519",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "string",
        name = "string/subs",
        signature = "(subs s start)\n(subs s start end)",
        completion = CompletionInfo(
            tailText = "Returns the substring of s from start (inclusive) to end (exclusive)",
            priority = PhelCompletionPriority.STRING_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = """
Returns the substring of s from start (inclusive) to end (exclusive). Like core <code>subs</code>, except that a nil <code>start</code> reads as 0 and a nil or false <code>end</code> as the end of s.
""",
            example = "(subs \"hello world\" 0 5) ; =&gt; \"hello\"",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/string.phel#L121",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "string",
        name = "string/trim",
        signature = "(trim s)",
        completion = CompletionInfo(
            tailText = "Removes whitespace from both ends of string",
            priority = PhelCompletionPriority.STRING_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = "Removes whitespace from both ends of string.",
            example = "(trim \"  hello  \") ; =&gt; \"hello\"",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/string.phel#L465",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "string",
        name = "string/trim-newline",
        signature = "(trim-newline s)",
        completion = CompletionInfo(
            tailText = "Removes all trailing newline or return characters from string",
            priority = PhelCompletionPriority.STRING_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = "Removes all trailing newline or return characters from string.",
            example = "(trim-newline \"hello\\n\\n\") ; =&gt; \"hello\"",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/string.phel#L429",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "string",
        name = "string/triml",
        signature = "(triml s)",
        completion = CompletionInfo(
            tailText = "Removes whitespace from the left side of string",
            priority = PhelCompletionPriority.STRING_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = "Removes whitespace from the left side of string.",
            example = "(triml \"  hello  \") ; =&gt; \"hello  \"",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/string.phel#L472",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "string",
        name = "string/trimr",
        signature = "(trimr s)",
        completion = CompletionInfo(
            tailText = "Removes whitespace from the right side of string",
            priority = PhelCompletionPriority.STRING_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = "Removes whitespace from the right side of string.",
            example = "(trimr \"  hello  \") ; =&gt; \"  hello\"",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/string.phel#L479",
                docs = "",
            ),
        ),
    ),
    PhelFunction(
        namespace = "string",
        name = "string/upper-case",
        signature = "(upper-case s)",
        completion = CompletionInfo(
            tailText = "Converts string to all upper-case",
            priority = PhelCompletionPriority.STRING_FUNCTIONS,
        ),
        documentation = DocumentationInfo(
            summary = "Converts string to all upper-case.",
            example = "(upper-case \"hello World\") ; =&gt; \"HELLO WORLD\"",
            links = DocumentationLinks(
                github = "https://github.com/phel-lang/phel-lang/blob/v1.0.0/src/phel/string.phel#L458",
                docs = "",
            ),
        ),
    )
)
