package org.phellang.unit.language

import com.intellij.psi.TokenType
import com.intellij.psi.tree.IElementType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.phellang.language.PhelLexer
import org.phellang.language.psi.PhelTypes

class PhelLexerTest {

    private fun tokenize(input: String): List<Pair<IElementType, String>> {
        val lexer = PhelLexer(null)
        lexer.reset(input, 0, input.length, PhelLexer.YYINITIAL)
        val tokens = mutableListOf<Pair<IElementType, String>>()
        while (true) {
            val type = lexer.advance() ?: break
            val text = input.substring(lexer.tokenStart, lexer.tokenEnd)
            tokens.add(type to text)
        }
        return tokens
    }

    private fun tokenTypes(input: String): List<IElementType> {
        return tokenize(input).map { it.first }
    }

    // --- Keywords ---

    /**
     * Phel 0.51 added CSS-style id and class shorthand to `phel.html` element tags:
     * `[:div#main.card.wide ...]`. The tag is one keyword, so `#` and `.` must stay inside it
     * rather than starting a dispatch form or an access operator.
     */
    @Test
    fun `html tag with css id and class shorthand lexes as one keyword`() {
        val tokens = tokenize("[:div#main.card.wide]")
        assertEquals(PhelTypes.BRACKET1, tokens[0].first)
        assertEquals(PhelTypes.KEYWORD_TOKEN, tokens[1].first)
        assertEquals(":div#main.card.wide", tokens[1].second)
        assertEquals(PhelTypes.BRACKET2, tokens[2].first)
    }

    // --- New short function syntax #( ---

    @Test
    fun `hash paren should tokenize as HASH_PAREN`() {
        val tokens = tokenize("#(+ % %2)")
        assertEquals(PhelTypes.HASH_PAREN, tokens[0].first)
        assertEquals("#(", tokens[0].second)
        assertEquals(PhelTypes.PAREN2, tokens.last().first)
    }

    // --- Reader conditionals ---

    @Test
    fun `reader conditional should tokenize as READER_COND`() {
        val tokens = tokenize("#?(:phel 1)")
        assertEquals(PhelTypes.READER_COND, tokens[0].first)
        assertEquals("#?(", tokens[0].second)
    }

    @Test
    fun `reader conditional splice should tokenize as READER_COND_SPLICE`() {
        val tokens = tokenize("#?@(:phel [1 2])")
        assertEquals(PhelTypes.READER_COND_SPLICE, tokens[0].first)
        assertEquals("#?@(", tokens[0].second)
    }

    // --- Regex literals ---

    @Test
    fun `regex literal should tokenize as REGEX_START and REGEX_BODY`() {
        val tokens = tokenize("""#"[a-z]+"""")
        assertEquals(PhelTypes.REGEX_START, tokens[0].first)
        assertEquals("#\"", tokens[0].second)
        assertEquals(PhelTypes.REGEX_BODY, tokens[1].first)
        assertEquals("[a-z]+\"", tokens[1].second)
    }

    @Test
    fun `regex literal with escapes should tokenize correctly`() {
        val tokens = tokenize("""#"foo\"bar"""")
        assertEquals(PhelTypes.REGEX_START, tokens[0].first)
        assertEquals(PhelTypes.REGEX_BODY, tokens[1].first)
    }

    @Test
    fun `regex literal may span lines`() {
        assertEquals(
            listOf(PhelTypes.REGEX_START to "#\"", PhelTypes.REGEX_BODY to "a\n  b\"", PhelTypes.PAREN2 to ")"),
            tokenize("#\"a\n  b\")"),
        )
    }

    // --- Deref ---

    @Test
    fun `at sign should tokenize as DEREF`() {
        val tokens = tokenize("@my-atom")
        assertEquals(PhelTypes.DEREF, tokens[0].first)
        assertEquals("@", tokens[0].second)
        assertEquals(PhelTypes.SYM, tokens[1].first)
    }

    @Test
    fun `tilde-at should still tokenize as TILDE_AT not DEREF`() {
        val tokens = tokenize("~@forms")
        assertEquals(PhelTypes.TILDE_AT, tokens[0].first)
        assertEquals("~@", tokens[0].second)
    }

    @Test
    fun `comma is treated as whitespace not unquote-splicing`() {
        val tokens = tokenize(",@forms")
        // Comma is whitespace in Phel; ,@ tokenizes as WHITE_SPACE then DEREF then symbol
        assertEquals(TokenType.WHITE_SPACE, tokens[0].first)
        assertEquals(PhelTypes.DEREF, tokens[1].first)
        assertEquals("@", tokens[1].second)
    }

    // --- Var quote ---

    @Test
    fun `hash-quote should tokenize as VAR_QUOTE`() {
        val tokens = tokenize("#'my-fn")
        assertEquals(PhelTypes.VAR_QUOTE, tokens[0].first)
        assertEquals("#'", tokens[0].second)
        assertEquals(PhelTypes.SYM, tokens[1].first)
    }

    // --- Symbolic numbers ---

    @Test
    fun `symbolic Inf should tokenize as SYMBOLIC_NUM`() {
        val tokens = tokenize("##Inf")
        assertEquals(1, tokens.size)
        assertEquals(PhelTypes.SYMBOLIC_NUM, tokens[0].first)
        assertEquals("##Inf", tokens[0].second)
    }

    @Test
    fun `symbolic negative Inf should tokenize as SYMBOLIC_NUM`() {
        val tokens = tokenize("##-Inf")
        assertEquals(1, tokens.size)
        assertEquals(PhelTypes.SYMBOLIC_NUM, tokens[0].first)
        assertEquals("##-Inf", tokens[0].second)
    }

    @Test
    fun `symbolic NaN should tokenize as SYMBOLIC_NUM`() {
        val tokens = tokenize("##NaN")
        assertEquals(1, tokens.size)
        assertEquals(PhelTypes.SYMBOLIC_NUM, tokens[0].first)
        assertEquals("##NaN", tokens[0].second)
    }

    /** The catch-all for malformed ones used to take the rest of the line, and win by being longer. */
    @Test
    fun `symbolic number ends where the next form starts`() {
        assertEquals(
            listOf(
                PhelTypes.SYMBOLIC_NUM to "##NaN",
                TokenType.WHITE_SPACE to " ",
                PhelTypes.SYMBOLIC_NUM to "##-Inf",
                PhelTypes.PAREN2 to ")",
            ),
            tokenize("##NaN ##-Inf)"),
        )
    }

    @Test
    fun `malformed symbolic number should tokenize as BAD_CHARACTER`() {
        val types = tokenTypes("##foo")
        assertEquals(1, types.size)
        assertEquals("BAD_CHARACTER", types[0].toString())
    }

    // --- Character literals ---

    @Test
    fun `octal char literal should tokenize as CHAR for one to three digits`() {
        for (src in listOf("\\o7", "\\o77", "\\o123")) {
            val tokens = tokenize(src)
            assertEquals(1, tokens.size, "unexpected token count for $src")
            assertEquals(PhelTypes.CHAR, tokens[0].first, "unexpected token type for $src")
            assertEquals(src, tokens[0].second)
        }
    }

    @Test
    fun `any character but whitespace makes a character literal`() {
        for (source in listOf("\\\u00e9", "\\\uD83D\uDE00", "\\)", "\\,", "\\\\")) {
            assertEquals(listOf(PhelTypes.CHAR to source), tokenize(source), source)
        }
        assertEquals(PhelTypes.SYM to "\\", tokenize("\\ a").first())
    }

    @Test
    fun `over-long octal escape should fall through to SYM`() {
        // `\o1234` exceeds the 3-digit octal escape, so it is a symbol, matching
        // the language lexer's `o[0-7]{1,3}` + identifier-continuation lookahead.
        val tokens = tokenize("\\o1234")
        assertEquals(1, tokens.size)
        assertEquals(PhelTypes.SYM, tokens[0].first)
    }

    @Test
    fun `php class FQN should tokenize as SYM not CHAR`() {
        for (src in listOf("\\DateTime", "\\Phel\\Lang\\Symbol")) {
            val tokens = tokenize(src)
            assertEquals(1, tokens.size, "unexpected token count for $src")
            assertEquals(PhelTypes.SYM, tokens[0].first, "unexpected token type for $src")
            assertEquals(src, tokens[0].second)
        }
    }

    // --- Radix literals ---

    @Test
    fun `binary radix literal should tokenize as RADIXNUM`() {
        val tokens = tokenize("2r1010")
        assertEquals(1, tokens.size)
        assertEquals(PhelTypes.RADIXNUM, tokens[0].first)
        assertEquals("2r1010", tokens[0].second)
    }

    @Test
    fun `hex radix literal should tokenize as RADIXNUM`() {
        val tokens = tokenize("16rFF")
        assertEquals(1, tokens.size)
        assertEquals(PhelTypes.RADIXNUM, tokens[0].first)
    }

    @Test
    fun `base36 radix literal should tokenize as RADIXNUM`() {
        val tokens = tokenize("36rZZ")
        assertEquals(1, tokens.size)
        assertEquals(PhelTypes.RADIXNUM, tokens[0].first)
    }

    // --- Ratio literals ---

    @Test
    fun `simple ratio literal should tokenize as RATIO`() {
        val tokens = tokenize("1/3")
        assertEquals(1, tokens.size)
        assertEquals(PhelTypes.RATIO, tokens[0].first)
        assertEquals("1/3", tokens[0].second)
    }

    @Test
    fun `zero-denominator ratio should tokenize as RATIO`() {
        val tokens = tokenize("1/0")
        assertEquals(1, tokens.size)
        assertEquals(PhelTypes.RATIO, tokens[0].first)
        assertEquals("1/0", tokens[0].second)
    }

    @Test
    fun `zero-over-zero ratio should tokenize as RATIO`() {
        val tokens = tokenize("0/0")
        assertEquals(1, tokens.size)
        assertEquals(PhelTypes.RATIO, tokens[0].first)
        assertEquals("0/0", tokens[0].second)
    }

    @Test
    fun `negative ratio should tokenize as RATIO`() {
        val tokens = tokenize("-7/2")
        assertEquals(1, tokens.size)
        assertEquals(PhelTypes.RATIO, tokens[0].first)
        assertEquals("-7/2", tokens[0].second)
    }

    @Test
    fun `positive-signed ratio should tokenize as RATIO`() {
        val tokens = tokenize("+5/8")
        assertEquals(1, tokens.size)
        assertEquals(PhelTypes.RATIO, tokens[0].first)
        assertEquals("+5/8", tokens[0].second)
    }

    @Test
    fun `multi-digit ratio should tokenize as RATIO`() {
        val tokens = tokenize("123/456")
        assertEquals(1, tokens.size)
        assertEquals(PhelTypes.RATIO, tokens[0].first)
        assertEquals("123/456", tokens[0].second)
    }

    @Test
    fun `decimal numerator should not be ratio`() {
        // Phel rejects it as "Invalid number: 1.5/2": it is neither a ratio nor a symbol.
        assertEquals(listOf(PhelTypes.NUMBER to "1.5/2"), tokenize("1.5/2"))
    }

    @Test
    fun `namespaced symbol is not a ratio`() {
        // str/split must remain a single SYM (not split as ratio attempt)
        val tokens = tokenize("str/split")
        assertEquals(1, tokens.size)
        assertEquals(PhelTypes.SYM, tokens[0].first)
        assertEquals("str/split", tokens[0].second)
    }

    // --- BigInt and BigDecimal suffixes ---

    @Test
    fun `integer with N suffix should tokenize as NUMBER`() {
        val tokens = tokenize("42N")
        assertEquals(1, tokens.size)
        assertEquals(PhelTypes.NUMBER, tokens[0].first)
        assertEquals("42N", tokens[0].second)
    }

    @Test
    fun `decimal with M suffix should tokenize as NUMBER`() {
        val tokens = tokenize("3.14M")
        assertEquals(1, tokens.size)
        assertEquals(PhelTypes.NUMBER, tokens[0].first)
        assertEquals("3.14M", tokens[0].second)
    }

    @Test
    fun `underscores separate the digits of every number`() {
        val expected = mapOf(
            "1_000" to PhelTypes.NUMBER,
            "-1_000N" to PhelTypes.NUMBER,
            "1_0.5M" to PhelTypes.NUMBER,
            "1_0/2_0" to PhelTypes.RATIO,
            "0xFF_FF" to PhelTypes.HEXNUM,
            "0b10_01" to PhelTypes.BINNUM,
            "0_17" to PhelTypes.NUMBER,
            "01_7" to PhelTypes.OCTNUM,
            "16rFF_FF" to PhelTypes.RADIXNUM,
        )

        for ((source, type) in expected) assertEquals(listOf(type to source), tokenize(source), source)
    }

    @Test
    fun `number prefixes read in either case and with a sign`() {
        val expected = mapOf(
            "0XFF" to PhelTypes.HEXNUM,
            "-0xff" to PhelTypes.HEXNUM,
            "0B11" to PhelTypes.BINNUM,
            "-2r101" to PhelTypes.RADIXNUM,
            "16RFF" to PhelTypes.RADIXNUM,
            "017" to PhelTypes.OCTNUM,
            "+.5" to PhelTypes.NUMBER,
            ".5e3" to PhelTypes.NUMBER,
        )

        for ((source, type) in expected) assertEquals(listOf(type to source), tokenize(source), source)
    }

    /** The compiler reads all of these as "Invalid number", so none of them is a symbol to resolve. */
    @Test
    fun `a malformed number is one number, not a symbol`() {
        for (source in listOf("08", "1_", "1__0", "0o17", "0xFFN", "0x_F", "1abc", "1.2.3", "1+", "-1a", "1.5N")) {
            assertEquals(listOf(PhelTypes.NUMBER to source), tokenize(source), source)
        }
    }

    @Test
    fun `a sign or a dot followed by anything else stays a symbol`() {
        for (source in listOf("+", "-", "+a", "-a", "->x", ".5.5", "...")) {
            assertEquals(listOf(PhelTypes.SYM to source), tokenize(source), source)
        }
    }

    // --- Namespaced maps ---

    @Test
    fun `namespaced map prefix is a token of its own before the brace`() {
        assertEquals(
            listOf(
                PhelTypes.NS_MAP_PREFIX to "#:my.app",
                PhelTypes.BRACE1 to "{",
                PhelTypes.KEYWORD_TOKEN to ":a",
                TokenType.WHITE_SPACE to " ",
                PhelTypes.NUMBER to "1",
                PhelTypes.BRACE2 to "}",
            ),
            tokenize("#:my.app{:a 1}"),
        )
    }

    @Test
    fun `namespaced map prefix needs the brace right after it`() {
        for (source in listOf("#:foo {:a 1}", "#::foo{:a 1}", "#:foo/x{:a 1}", "#:foo")) {
            assertEquals(TokenType.BAD_CHARACTER, tokenize(source).first().first, source)
        }
    }

    // --- Shebang ---

    @Test
    fun `hash-bang comments out the rest of the line anywhere`() {
        assertEquals(PhelTypes.LINE_COMMENT to "#!/usr/bin/env phel", tokenize("#!/usr/bin/env phel\n(f)").first())
        assertEquals(
            listOf(PhelTypes.SYM to "a", TokenType.WHITE_SPACE to " ", PhelTypes.LINE_COMMENT to "#! note"),
            tokenize("a #! note"),
        )
    }

    // --- Nameless keywords ---

    @Test
    fun `colons without a name are not a keyword token`() {
        assertEquals(listOf(PhelTypes.COLON to ":"), tokenize(":"))
        assertEquals(listOf(PhelTypes.COLONCOLON to "::"), tokenize("::"))
    }

    @Test
    fun `keyword keeps every character an atom may hold`() {
        for (source in listOf(":a/b/c", ":a'", ":a:b", ":-1", ":1a", "::a/b", ":a~b", ":a^b", ":/", ":a/")) {
            assertEquals(listOf(PhelTypes.KEYWORD_TOKEN to source), tokenize(source), source)
        }
    }

    // --- Symbol names with ' and # ---

    @Test
    fun `symbol with trailing hash for auto-gensym should tokenize as single SYM`() {
        val tokens = tokenize("x#")
        assertEquals(1, tokens.size)
        assertEquals(PhelTypes.SYM, tokens[0].first)
        assertEquals("x#", tokens[0].second)
    }

    @Test
    fun `symbol with embedded quote should tokenize as single SYM`() {
        val tokens = tokenize("a'b")
        assertEquals(1, tokens.size)
        assertEquals(PhelTypes.SYM, tokens[0].first)
        assertEquals("a'b", tokens[0].second)
    }

    @Test
    fun `tilde and caret inside a symbol belong to it`() {
        for (source in listOf("a~b", "a^b")) assertEquals(listOf(PhelTypes.SYM to source), tokenize(source), source)
    }

    @Test
    fun `a string ends at its closing quote whatever follows`() {
        assertEquals(listOf("[", "\"a\"", "~", "x", "]"), tokenize("[\"a\"~x]").map { it.second })
        assertEquals(listOf(PhelTypes.STRING, PhelTypes.STRING), tokenTypes("\"a\"\"b\""))
        assertEquals(listOf(PhelTypes.STRING, PhelTypes.KEYWORD_TOKEN), tokenTypes("\"x\":k"))
    }

    @Test
    fun `a character ends before punctuation, and a backslash name does not`() {
        assertEquals(listOf(PhelTypes.CHAR, PhelTypes.KEYWORD_TOKEN), tokenTypes("\\a:k"))
        assertEquals(listOf(PhelTypes.CHAR, PhelTypes.TILDE), tokenTypes("\\a~"))
        assertEquals(listOf(PhelTypes.CHAR, PhelTypes.QUOTE, PhelTypes.SYM), tokenTypes("\\a'x"))
        for (name in listOf("\\DateTime", "\\Foo\\Bar", "\\Foo.", "\\Foo::BAR", "\\newlines", "\\u12345", "\\")) {
            assertEquals(listOf(PhelTypes.SYM to name), tokenize(name))
        }
    }

    @Test
    fun `a symbolic number ends before punctuation`() {
        assertEquals(listOf(PhelTypes.SYMBOLIC_NUM, PhelTypes.QUOTE, PhelTypes.SYM), tokenTypes("##Inf'a"))
        assertEquals(listOf(TokenType.BAD_CHARACTER), tokenTypes("##Infinity"))
    }

    @Test
    fun `an unclosed regex runs to the end like an unclosed string`() {
        assertEquals(listOf(PhelTypes.REGEX_START, TokenType.BAD_CHARACTER), tokenTypes("#\"a)\n(b c)\n"))
    }

    @Test
    fun `leading quote is still QUOTE not part of symbol`() {
        val tokens = tokenize("'foo")
        assertEquals(PhelTypes.QUOTE, tokens[0].first)
        assertEquals("'", tokens[0].second)
        assertEquals(PhelTypes.SYM, tokens[1].first)
        assertEquals("foo", tokens[1].second)
    }

    // --- Tokens that are NOT reader macros (regression tests for removed-syntax handling) ---

    @Test
    fun `pipe character is now a plain symbol not a short-fn opener`() {
        val tokens = tokenize("|(foo)")
        // | is now part of a symbol; (foo) remains a list
        assertEquals(PhelTypes.SYM, tokens[0].first)
    }

    @Test
    fun `comma is now treated as whitespace not an unquote reader macro`() {
        val tokens = tokenize(",x")
        // Comma is whitespace; [0] is WHITE_SPACE, [1] is the symbol x
        assertEquals(TokenType.WHITE_SPACE, tokens[0].first)
        assertEquals(PhelTypes.SYM, tokens[1].first)
        assertEquals("x", tokens[1].second)
    }

    /**
     * Phel v0.50.0 removed the bare `#` line comment, so `#` heads no token of its own: the reader
     * rejects it and the rest of the line is read as ordinary forms. Rejecting the character is the
     * contract — do not "fix" this by reviving a comment rule.
     */
    @Test
    fun `bare hash line comment is rejected, not lexed as a comment`() {
        val tokens = tokenize("# old comment\n(+ 1 2)")

        assertEquals(TokenType.BAD_CHARACTER, tokens[0].first)
        assertEquals("#", tokens[0].second)
        // The remainder is read as code, not swallowed as comment text.
        assertEquals(PhelTypes.SYM, tokens[2].first)
        assertEquals("old", tokens[2].second)
    }

    /** `#| ... |#` went with it: `#` is rejected and the delimiters fall out as plain symbols. */
    @Test
    fun `hash-pipe block comment is rejected, not lexed as a comment`() {
        val tokens = tokenize("#| block |# (+ 1 2)")

        assertEquals(TokenType.BAD_CHARACTER, tokens[0].first)
        assertEquals("#", tokens[0].second)
        assertEquals(PhelTypes.SYM, tokens[1].first)
        assertEquals("|", tokens[1].second)
        // `block` is code, not comment text.
        assertEquals(PhelTypes.SYM, tokens[3].first)
        assertEquals("block", tokens[3].second)
    }

    /**
     * The trailing `$` auto-gensym was replaced by a trailing `#`. Both are ordinary symbol
     * characters to the lexer, so this pins that neither is given reader-macro meaning.
     */
    @Test
    fun `trailing dollar is an ordinary symbol, not auto-gensym`() {
        val tokens = tokenize("foo$")

        assertEquals(1, tokens.size, "expected a single symbol, got $tokens")
        assertEquals(PhelTypes.SYM, tokens[0].first)
        assertEquals("foo$", tokens[0].second)
    }

    /** `$1` was a `|(...)` short-fn parameter; with that syntax gone it is just a name. */
    @Test
    fun `dollar-digit is an ordinary symbol, not a short-fn parameter`() {
        val tokens = tokenize("$1")

        assertEquals(1, tokens.size, "expected a single symbol, got $tokens")
        assertEquals(PhelTypes.SYM, tokens[0].first)
        assertEquals("$1", tokens[0].second)
    }

    // --- Dot-separated namespaces (v0.32.0+): phel.core/fn, clojure.core/fn ---

    @Test
    fun `dot-separated namespace should tokenize as single SYM`() {
        val tokens = tokenize("phel.core/map")
        assertEquals(1, tokens.size)
        assertEquals(PhelTypes.SYM, tokens[0].first)
        assertEquals("phel.core/map", tokens[0].second)
    }

    @Test
    fun `clojure-style dot namespace should tokenize as single SYM`() {
        val tokens = tokenize("clojure.string/upper-case")
        assertEquals(1, tokens.size)
        assertEquals(PhelTypes.SYM, tokens[0].first)
        assertEquals("clojure.string/upper-case", tokens[0].second)
    }

    // --- Tagged literal dispatch: #inst, #uuid, #regex, #php, generic #<name> ---

    @Test
    fun `hash-inst tokenizes as TAG`() {
        val tokens = tokenize("#inst \"2020-01-01\"")
        assertEquals(PhelTypes.TAG, tokens[0].first)
        assertEquals("#inst", tokens[0].second)
    }

    @Test
    fun `hash-uuid tokenizes as TAG`() {
        val tokens = tokenize("#uuid \"abc\"")
        assertEquals(PhelTypes.TAG, tokens[0].first)
        assertEquals("#uuid", tokens[0].second)
    }

    @Test
    fun `hash-php tokenizes as TAG`() {
        val tokens = tokenize("#php [1 2 3]")
        assertEquals(PhelTypes.TAG, tokens[0].first)
        assertEquals("#php", tokens[0].second)
    }

    @Test
    fun `namespaced tagged literal tokenizes as single TAG`() {
        val tokens = tokenize("#my.app/Person {:name \"a\"}")
        assertEquals(PhelTypes.TAG, tokens[0].first)
        assertEquals("#my.app/Person", tokens[0].second)
    }

    @Test
    fun `dotted tag name tokenizes as single TAG`() {
        val tokens = tokenize("#my.app.sub/Thing []")
        assertEquals(PhelTypes.TAG, tokens[0].first)
        assertEquals("#my.app.sub/Thing", tokens[0].second)
    }

    @Test
    fun `dotted tag without namespace tokenizes as single TAG`() {
        val tokens = tokenize("#my.app []")
        assertEquals(PhelTypes.TAG, tokens[0].first)
        assertEquals("#my.app", tokens[0].second)
    }

    // --- Existing syntax preserved ---

    @Test
    fun `set literal should still tokenize correctly`() {
        val tokens = tokenize("#{1 2}")
        assertEquals(PhelTypes.HASH_BRACE, tokens[0].first)
    }

    @Test
    fun `form comment should still tokenize correctly`() {
        val tokens = tokenize("#_foo")
        assertEquals(PhelTypes.FORM_COMMENT, tokens[0].first)
    }

    @Test
    fun `tilde unquote should tokenize correctly`() {
        val tokens = tokenize("~x")
        assertEquals(PhelTypes.TILDE, tokens[0].first)
    }

    @Test
    fun `semicolon line comment should tokenize correctly`() {
        val tokens = tokenize("; a comment")
        assertEquals(PhelTypes.LINE_COMMENT, tokens[0].first)
    }

    // --- PHP interop operators (names contain reader-macro chars ^ ~ @) ---

    @Test
    fun `php caret operator should tokenize as single SYM not HAT`() {
        val tokens = tokenize("php/^")
        assertEquals(1, tokens.size)
        assertEquals(PhelTypes.SYM, tokens[0].first)
        assertEquals("php/^", tokens[0].second)
    }

    @Test
    fun `php caret in a call keeps operator and args separate`() {
        val tokens = tokenize("(php/^ 1 2)")
        assertEquals(PhelTypes.PAREN1, tokens[0].first)
        assertEquals(PhelTypes.SYM, tokens[1].first)
        assertEquals("php/^", tokens[1].second)
        // No stray HAT token — the ^ stayed inside the symbol
        assertEquals(false, tokens.any { it.first == PhelTypes.HAT })
        assertEquals(PhelTypes.PAREN2, tokens.last().first)
    }

    @Test
    fun `php tilde operator should tokenize as single SYM not TILDE`() {
        val tokens = tokenize("php/~")
        assertEquals(1, tokens.size)
        assertEquals(PhelTypes.SYM, tokens[0].first)
        assertEquals("php/~", tokens[0].second)
    }

    @Test
    fun `php at operator should tokenize as single SYM not DEREF`() {
        val tokens = tokenize("php/@")
        assertEquals(1, tokens.size)
        assertEquals(PhelTypes.SYM, tokens[0].first)
        assertEquals("php/@", tokens[0].second)
    }

    @Test
    fun `php logical and operator should tokenize as single SYM`() {
        val tokens = tokenize("php/&&")
        assertEquals(1, tokens.size)
        assertEquals(PhelTypes.SYM, tokens[0].first)
        assertEquals("php/&&", tokens[0].second)
    }

    @Test
    fun `php strict-not-equals operator should tokenize as single SYM`() {
        val tokens = tokenize("php/!==")
        assertEquals(1, tokens.size)
        assertEquals(PhelTypes.SYM, tokens[0].first)
        assertEquals("php/!==", tokens[0].second)
    }

    @Test
    fun `leading caret is still HAT for metadata`() {
        val tokens = tokenize("^:foo")
        assertEquals(PhelTypes.HAT, tokens[0].first)
        assertEquals("^", tokens[0].second)
    }
}
