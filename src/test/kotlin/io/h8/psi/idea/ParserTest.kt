package io.h8.psi.idea

import com.intellij.psi.PsiErrorElement
import com.intellij.psi.impl.DebugUtil
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import io.h8.psi.idea.psi.PsiCfgDirective
import io.h8.psi.idea.psi.PsiCfgElement
import io.h8.psi.idea.psi.PsiCfgField
import io.h8.psi.idea.psi.PsiCfgFile
import io.h8.psi.idea.psi.PsiCfgInjection
import io.h8.psi.idea.psi.PsiCfgMap
import io.h8.psi.idea.psi.PsiCfgScalar
import io.h8.psi.idea.psi.PsiCfgSequence

class ParserTest : BasePlatformTestCase() {
    private fun parse(text: String): PsiCfgFile = myFixture.configureByText("t.psi", text) as PsiCfgFile

    private fun outline(file: PsiCfgFile): String {
        val out = StringBuilder()
        fun walk(element: com.intellij.psi.PsiElement, depth: Int) {
            val line = when (element) {
                is PsiCfgField -> "field " + element.keyPath.text + (if (element.replaces) " :=" else "") +
                    (element.tag?.let { " @$it" } ?: "") + (if (element.secret) " !" else "")
                is PsiCfgMap -> if (element.braced) "{map}" else "map"
                is PsiCfgSequence -> if (element.bracketed) "[seq]" else "seq"
                is PsiCfgElement -> "-" + (element.tag?.let { " @$it" } ?: "") + (if (element.secret) " !" else "")
                is PsiCfgScalar -> "scalar " + element.text.lineSequence().first()
                is PsiCfgInjection -> "inject " + element.text
                else -> null
            }
            val next = if (line != null) {
                out.append("  ".repeat(depth)).append(line).append('\n')
                depth + 1
            } else depth
            if (element !is PsiCfgInjection) for (child in element.children) walk(child, next)
        }
        walk(file, 0)
        return out.toString().trimEnd()
    }

    fun testBracedAndIndented() {
        val file = parse(
            """
            server:
              host: example.com
              ports:
                - 80
                - 443
              tls { enabled: true, protocols: [TLSv1.3] }
            a.b := @t x
            """.trimIndent(),
        )
        assertEquals(
            """
            field server
              map
                field host
                  scalar example.com
                field ports
                  seq
                    -
                      scalar 80
                    -
                      scalar 443
                field tls
                  {map}
                    field enabled
                      scalar true
                    field protocols
                      [seq]
                        scalar TLSv1.3
            field a.b := @t
              scalar x
            """.trimIndent(),
            outline(file),
        )
    }

    /** A `!` marks the block below past a comment. */
    fun testSecretBlockPastComment() {
        assertEquals("field api !\n  map\n    field k\n      scalar v\nfield z\n  scalar 1", outline(parse("api: ! // c\n  k: v\nz: 1")))
    }

    /** A line that starts with a doc comment starts where the comment does; any other comment is indentation. */
    fun testDocCommentStartsItsLine() {
        val sources = listOf(
            "a:\n  /** d */ b: 1\n  c: 2" to
                "field a\n  map\n    field b\n      scalar 1\n    field c\n      scalar 2",
            "a:\n  /** d\n  e */ b: 1\n  c: 2" to
                "field a\n  map\n    field b\n      scalar 1\n    field c\n      scalar 2",
            "a:\n  x: 1\n/** d */ b: 2" to
                "field a\n  map\n    field x\n      scalar 1\nfield b\n  scalar 2",
            "/** d */ a:\n  b: 1" to
                "field a\n  map\n    field b\n      scalar 1",
            "a:\n/** d */ b: 1" to
                "field a\nfield b\n  scalar 1",
            "a:\n  b:\n  /** d */ c: 1" to
                "field a\n  map\n    field b\n    field c\n      scalar 1",
            "a:\n  - /** d */ b: 1\n    c: 2" to
                "field a\n  seq\n    -\n      map\n        field b\n          scalar 1\n        field c\n          scalar 2",
            "a:\n  /* c */ /** d */ b: 1\n          c: 2" to
                "field a\n  map\n    field b\n      scalar 1\n    field c\n      scalar 2",
            "a:\n      /** d */\n  b: 1\n  c: 2" to
                "field a\n  map\n    field b\n      scalar 1\n    field c\n      scalar 2",
            "a:\n  /* c */ b: 1\n          c: 2" to
                "field a\n  map\n    field b\n      scalar 1\n    field c\n      scalar 2",
        )
        for ((source, tree) in sources) assertEquals(source, tree, outline(parse(source)))
    }

    fun testMapElements() {
        val file = parse(
            """
            servers:
              - host: a
                port: 1
              - host: b
            top: 1
            """.trimIndent(),
        )
        assertEquals(
            """
            field servers
              seq
                -
                  map
                    field host
                      scalar a
                    field port
                      scalar 1
                -
                  map
                    field host
                      scalar b
            field top
              scalar 1
            """.trimIndent(),
            outline(file),
        )
    }

    fun testInjectionsAndDirectives() {
        val file = parse("#include(file: \"x\")*\nb { \$a*, x: 3 }\nc: [\$d*, e]")
        assertEquals(
            """
            inject #include(file: "x")*
            field b
              {map}
                inject ${'$'}a*
                field x
                  scalar 3
            field c
              [seq]
                inject ${'$'}d*
                scalar e
            """.trimIndent(),
            outline(file),
        )
    }

    /** `!` stands where a tag does: before a value, last on the line of a block's key or `- `, before an injection. */
    fun testSecrets() {
        val file = parse(
            """
            db.password: @pg !"x"
            api: !
              key: k
              hosts: [a, b]
            list:
              - !
                k: v
              - !${'$'}a
            c { !${'$'}d*, e: 1 }
            n: !hunter2
            """.trimIndent(),
        )
        assertEquals(
            """
            field db.password @pg !
              scalar "x"
            field api !
              map
                field key
                  scalar k
                field hosts
                  [seq]
                    scalar a
                    scalar b
            field list
              seq
                - !
                  map
                    field k
                      scalar v
                - !
            field c
              {map}
                inject ${'$'}d*
                field e
                  scalar 1
            field n
              scalar !hunter2
            """.trimIndent(),
            outline(file),
        )
        val scalar = PsiTreeUtil.findChildrenOfType(file, PsiCfgScalar::class.java).first()
        assertEquals("pg", scalar.tag)
    }

    /** A marked injection opens a block as an unmarked one does. */
    fun testMarkedInjectionOpensABlock() {
        val file = parse("a:\n  !${'$'}x*\n  b: 1")
        assertEquals(
            """
            field a
              map
                inject ${'$'}x*
                field b
                  scalar 1
            """.trimIndent(),
            outline(file),
        )
    }

    fun testArgumentsAreValues() {
        val file = parse("a: #env(name: x, default { min: 1 }, [1, \$b], #e(y), opts: { k: \"{\$.v}\" })")
        assertEquals(
            """
            field a
              scalar x
              {map}
                field min
                  scalar 1
              [seq]
                scalar 1
              scalar y
              {map}
                field k
                  scalar "{${'$'}.v}"
            """.trimIndent(),
            outline(file),
        )
        val directive = PsiTreeUtil.findChildOfType(file, PsiCfgDirective::class.java)!!
        assertEquals(listOf("name", "default", null, null, "opts"), directive.arguments.map { it.key?.name })
        assertEquals(
            listOf("PsiCfgScalar", "PsiCfgMap", "PsiCfgSequence", "PsiCfgDirective(e)", "PsiCfgMap"),
            directive.arguments.map { it.value.toString() },
        )
    }

    fun testBraceClosesIndentedBlocks() {
        val file = parse("a {\n  b:\n    c: 1 }\nd: 2")
        assertEquals(
            """
            field a
              {map}
                field b
                  map
                    field c
                      scalar 1
            field d
              scalar 2
            """.trimIndent(),
            outline(file),
        )
    }

    /** Every source gives a tree holding all of its text, and no error: cfg-psi reports them. */
    fun testCorpusParsesWhole() {
        for (source in LexerTest.corpus()) {
            val text = source.readText()
            val file = parse(text)
            assertEquals(source.name, text, file.text)
            assertEmpty(source.name, PsiTreeUtil.findChildrenOfType(file, PsiErrorElement::class.java))
            DebugUtil.psiToString(file, true)
        }
    }

    fun testBrokenInputStillParses() {
        for (text in listOf("a:", "{", "}", "]", "a: [", "a: {b: ", "#x(", "- ", "a:\n  - x\n b: 1", "\"\"\"\nabc", "`a")) {
            assertEquals(text, parse(text).text)
        }
    }
}
