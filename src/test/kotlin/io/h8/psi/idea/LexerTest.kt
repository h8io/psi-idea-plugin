package io.h8.psi.idea

import io.h8.psi.idea.lexer.PsiCfgLexer
import junit.framework.TestCase
import java.io.File

class LexerTest : TestCase() {
    private fun tokens(text: String): List<String> {
        val lexer = PsiCfgLexer()
        lexer.start(text)
        val out = mutableListOf<String>()
        while (lexer.tokenType != null) {
            val type = lexer.tokenType.toString().removePrefix("PsiCfgTokenType.")
            if (type != "WHITE_SPACE") out += type + "(" + text.substring(lexer.tokenStart, lexer.tokenEnd) + ")"
            lexer.advance()
        }
        return out
    }

    fun testFieldsAndValues() {
        assertEquals(
            listOf("KEY(a)", "COLON(:)", "SCALAR(1)", "KEY(b)", "REPLACE(:=)", "NULL(null)"),
            tokens("a: 1\nb := null"),
        )
    }

    fun testDottedKeyAndDottedValue() {
        assertEquals(
            listOf("KEY(a)", "DOT(.)", "QUOTED_KEY(`b.c`)", "DOT(.)", "KEY(d)", "COLON(:)", "SCALAR(x.y)"),
            tokens("a.`b.c`.d: x.y"),
        )
    }

    fun testColonInsideValue() {
        assertEquals(listOf("KEY(url)", "COLON(:)", "SCALAR(http://host:8080/a)"), tokens("url: http://host:8080/a"))
        assertEquals(listOf("SCALAR(a:b)"), tokens("a:b"))
    }

    /** After a `:` a word followed by `{` is a value, the `{` ordinary in it; where a key may stand it opens a block. */
    fun testBraceAfterAWordInAValue() {
        assertEquals(listOf("KEY(a)", "COLON(:)", "SCALAR(f{1)"), tokens("a: f{1"))
        assertEquals(listOf("KEY(a)", "REPLACE(:=)", "SCALAR(f{1)"), tokens("a :=\tf{1"))
        assertEquals(listOf("KEY(a)", "COLON(:)", "SCALAR(x{#env(name: \"HOME\")}.d)"), tokens("a: x{#env(name: \"HOME\")}.d"))
        assertEquals(
            listOf("KEY(a)", "LBRACE({)", "KEY(b)", "LBRACE({)", "KEY(c)", "COLON(:)", "SCALAR(1)", "RBRACE(})", "RBRACE(})"),
            tokens("a { b { c: 1 } }"),
        )
        assertEquals(listOf("KEY(a)", "COLON(:)", "LBRACE({)", "KEY(b)", "LBRACE({)", "RBRACE(})", "RBRACE(})"), tokens("a: { b {} }"))
        assertEquals(listOf("DASH(-)", "KEY(k)", "LBRACE({)", "RBRACE(})"), tokens("- k {}"))
    }

    fun testBlockForm() {
        assertEquals(
            listOf("KEY(tls)", "LBRACE({)", "KEY(on)", "COLON(:)", "SCALAR(true)", "RBRACE(})"),
            tokens("tls { on: true }"),
        )
    }

    fun testSubstitutions() {
        assertEquals(listOf("KEY(a)", "COLON(:)", "SUBSTITUTION(\$b.c[0])"), tokens("a: \$b.c[0]"))
        assertEquals(listOf("KEY(a)", "COLON(:)", "SUBSTITUTION(\$b)", "STAR(*)"), tokens("a: \$b*"))
        assertEquals(listOf("KEY(u)", "COLON(:)", "SCALAR(jdbc:\$host/db)"), tokens("u: jdbc:\$host/db"))
        assertEquals(listOf("KEY(a)", "COLON(:)", "SUBSTITUTION(\$?`odd key`)"), tokens("a: \$?`odd key`"))
    }

    fun testRelativePaths() {
        assertEquals(listOf("KEY(a)", "COLON(:)", "SUBSTITUTION(\$.x)"), tokens("a: \$.x"))
        assertEquals(listOf("KEY(a)", "COLON(:)", "SUBSTITUTION(\$..[0].y)"), tokens("a: \$..[0].y"))
        assertEquals(listOf("KEY(a)", "COLON(:)", "SUBSTITUTION(\$?.x)", "STAR(*)"), tokens("a: \$?.x*"))
        // dots with nothing after them are no path
        assertEquals(listOf("KEY(a)", "COLON(:)", "SCALAR(\$.)"), tokens("a: \$."))
    }

    /** Outside quotes `${`, `{$` and `{#` open nothing: cfg-psi reports them and reads them as text to their `}`. */
    fun testBracesOutsideQuotesAreText() {
        assertEquals(listOf("KEY(a)", "COLON(:)", "SCALAR(\${h; join(\", \")})"), tokens("a: \${h; join(\", \")}"))
        assertEquals(listOf("KEY(a)", "COLON(:)", "SCALAR(/x{#env(name: \"HOME\")}.d)"), tokens("a: /x{#env(name: \"HOME\")}.d"))
        assertEquals(listOf("KEY(a)", "COLON(:)", "SCALAR(5{\$h})"), tokens("a: 5{\$h}"))
        // at the start of a value a `{` opens a block
        assertEquals(
            listOf("KEY(a)", "COLON(:)", "LBRACE({)", "SUBSTITUTION(\$b)", "STAR(*)", "RBRACE(})"),
            tokens("a: {\$b*}"),
        )
    }

    fun testCallsInQuotes() {
        // a quote or a brace in a call's arguments closes nothing
        val call = "\"<{#prop(name: \"p\", default: \"}\\\"\")}> {\$h; join(\"}\")}\""
        assertEquals(listOf("KEY(a)", "COLON(:)", "STRING($call)"), tokens("a: $call"))
        val nested = "\"{#d(x: { y: [1, \"{#e(z)}\"] })}\""
        assertEquals(listOf("KEY(a)", "COLON(:)", "STRING($nested)"), tokens("a: $nested"))
        // an escaped `\{` opens nothing, and `${` in quotes is text
        assertEquals(listOf("KEY(a)", "COLON(:)", "STRING(\"\\{#x \${y}\")"), tokens("a: \"\\{#x \${y}\""))
        // a call left open is a `{` and text
        assertEquals(listOf("KEY(a)", "COLON(:)", "STRING(\"{#d(\")", "SCALAR(x)"), tokens("a: \"{#d(\" x"))
        val block = "\"\"\"\n  {#d(x: \"}\\\"\")} z\n  \"\"\""
        assertEquals(listOf("KEY(a)", "COLON(:)", "TEXT_BLOCK($block)"), tokens("a: $block"))
    }

    fun testArgumentsAreValues() {
        assertEquals(
            listOf(
                "DIRECTIVE(#env)", "LPAREN(()", "KEY(name)", "COLON(:)", "SCALAR(x)", "COMMA(,)",
                "KEY(default)", "LBRACE({)", "KEY(min)", "COLON(:)", "SCALAR(1)", "RBRACE(})", "COMMA(,)",
                "SUBSTITUTION(\$a.b)", "RPAREN())",
            ),
            tokens("#env(name: x, default { min: 1 }, \$a.b)"),
        )
    }

    fun testStrings() {
        assertEquals(
            listOf("KEY(a)", "COLON(:)", "STRING(\"x \\\" {\$y}\")", "KEY(b)", "COLON(:)", "RAW_STRING('it\\'s')"),
            tokens("a: \"x \\\" {\$y}\"\nb: 'it\\'s'"),
        )
    }

    fun testTextBlockIsOneToken() {
        val text = "a: \"\"\"< +\n  x: 1\n  \"q\" \"\"\"\"\nb: 2"
        assertEquals(
            listOf("KEY(a)", "COLON(:)", "TEXT_BLOCK(\"\"\"< +\n  x: 1\n  \"q\" \"\"\"\")", "KEY(b)", "COLON(:)", "SCALAR(2)"),
            tokens(text),
        )
    }

    fun testCommentsNestAndStayInScalars() {
        assertEquals(
            listOf("BLOCK_COMMENT(/* a /* b */ c */)", "KEY(u)", "COLON(:)", "SCALAR(http://h)", "LINE_COMMENT(// x)"),
            tokens("/* a /* b */ c */ u: http://h // x"),
        )
        assertEquals(listOf("DOC_COMMENT(/** d */)", "BLOCK_COMMENT(/**/)"), tokens("/** d */ /**/"))
    }

    fun testTagsDirectivesAndElements() {
        assertEquals(
            listOf(
                "KEY(t)", "COLON(:)", "TAG(@duration)", "SCALAR(5s)",
                "DIRECTIVE(#include)", "LPAREN(()", "KEY(file)", "COLON(:)", "STRING(\"x\")", "RPAREN())", "STAR(*)",
                "DASH(-)", "SCALAR(-5)",
            ),
            tokens("t: @duration 5s\n#include(file: \"x\")*\n- -5"),
        )
    }

    /** `!` marks the block below past whitespace and comments. */
    fun testSecretEndsLine() {
        fun marked(text: String) = "SECRET(!)" in tokens(text)
        assertTrue(marked("p: ! \n  k: v"))
        assertTrue(marked("p: ! // c\n  k: v"))
        assertTrue(marked("p: !// c\n  k: v"))
        assertTrue(marked("p: ! /* c */ \t/**/ // d\n  k: v"))
        assertTrue(marked("p: ! /* a /* b */ c */\n  k: v"))
        assertTrue(marked("p: !/* c\n */\n  k: v"))
        assertFalse(marked("n: ! /* c */ x"))
        assertFalse(marked("n: ! /** d */"))
    }

    /** `!` marks what is not a bare word, after a tag if any; before a bare word, or followed by a space, it is text. */
    fun testSecrets() {
        assertEquals(listOf("KEY(p)", "COLON(:)", "SECRET(!)", "STRING(\"x\")"), tokens("p: !\"x\""))
        assertEquals(listOf("KEY(p)", "COLON(:)", "TAG(@pg)", "SECRET(!)", "RAW_STRING('x')"), tokens("p: @pg !'x'"))
        assertEquals(listOf("KEY(p)", "COLON(:)", "SECRET(!)", "SUBSTITUTION(\$a.b)"), tokens("p: !\$a.b"))
        assertEquals(listOf("KEY(p)", "COLON(:)", "SECRET(!)", "SUBSTITUTION(\$?.x)"), tokens("p: !\$?.x"))
        assertEquals(
            listOf("KEY(p)", "COLON(:)", "SECRET(!)", "DIRECTIVE(#env)", "LPAREN(()", "SCALAR(PW)", "RPAREN())"),
            tokens("p: !#env(PW)"),
        )
        assertEquals(listOf("KEY(p)", "COLON(:)", "SECRET(!)", "LBRACKET([)", "SCALAR(a)", "RBRACKET(])"), tokens("p: ![a]"))
        assertEquals(
            listOf("KEY(p)", "COLON(:)", "SECRET(!)", "LBRACE({)", "KEY(k)", "COLON(:)", "SCALAR(v)", "RBRACE(})"),
            tokens("p: !{k: v}"),
        )
        assertEquals(listOf("KEY(p)", "COLON(:)", "SECRET(!)", "KEY(k)", "COLON(:)", "SCALAR(v)"), tokens("p: !\n  k: v"))
        assertEquals(listOf("KEY(p)", "COLON(:)", "SECRET(!)", "KEY(k)", "COLON(:)", "SCALAR(v)"), tokens("p: !\r\n  k: v"))
        assertEquals(listOf("DASH(-)", "SECRET(!)"), tokens("- !"))
        assertEquals(listOf("KEY(c)", "LBRACE({)", "SECRET(!)", "SUBSTITUTION(\$a)", "STAR(*)", "RBRACE(})"), tokens("c { !\$a* }"))
        // a second mark and a mark before a tag are cfg-psi's errors, lexed as marks
        assertEquals(listOf("KEY(a)", "COLON(:)", "SECRET(!)", "SECRET(!)", "STRING(\"x\")"), tokens("a: !!\"x\""))
        assertEquals(listOf("KEY(b)", "COLON(:)", "SECRET(!)", "TAG(@t)", "STRING(\"x\")"), tokens("b: !@t \"x\""))
        // text
        assertEquals(listOf("KEY(n)", "COLON(:)", "SCALAR(!hunter2)"), tokens("n: !hunter2"))
        assertEquals(listOf("KEY(n)", "COLON(:)", "SCALAR(!\$5)"), tokens("n: !\$5"))
        assertEquals(listOf("KEY(n)", "COLON(:)", "SCALAR(!)", "SCALAR(x)"), tokens("n: ! x"))
        assertEquals(listOf("KEY(n)", "COLON(:)", "SCALAR(a!\"b\")"), tokens("n: a!\"b\""))
    }

    /** Lexing again from the start of any token in the initial state gives the same tokens from there on. */
    fun testRestartsFromAnyTokenInTheInitialState() {
        for (file in corpus()) {
            val text = file.readText()
            val all = lex(text, 0, 0)
            for ((index, token) in all.withIndex()) {
                if (token.state != 0) continue
                assertEquals("restart in ${file.name} at ${token.start}", all.drop(index), lex(text, token.start, 0))
            }
        }
    }

    fun testCoversEveryCharacterOfTheCorpus() {
        for (file in corpus()) {
            val text = file.readText()
            val all = lex(text, 0, 0)
            var at = 0
            for (token in all) {
                assertEquals("gap in ${file.name}", at, token.start)
                assertTrue("empty token in ${file.name} at $at", token.end > token.start)
                at = token.end
            }
            assertEquals(text.length, at)
        }
    }

    private data class Token(val type: String, val start: Int, val end: Int, val state: Int)

    private fun lex(text: String, start: Int, state: Int): List<Token> {
        val lexer = PsiCfgLexer()
        lexer.start(text, start, text.length, state)
        val out = mutableListOf<Token>()
        while (lexer.tokenType != null) {
            out += Token(lexer.tokenType.toString(), lexer.tokenStart, lexer.tokenEnd, lexer.state)
            lexer.advance()
        }
        return out
    }

    companion object {
        fun corpus(): List<File> =
            File(LexerTest::class.java.classLoader.getResource("corpus")!!.toURI()).listFiles()!!
                .filter { it.name.endsWith(".psi") }.sortedBy { it.name }
    }
}
