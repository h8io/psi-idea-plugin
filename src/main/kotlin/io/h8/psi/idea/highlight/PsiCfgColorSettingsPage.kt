package io.h8.psi.idea.highlight

import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.fileTypes.SyntaxHighlighter
import com.intellij.openapi.options.colors.AttributesDescriptor
import com.intellij.openapi.options.colors.ColorDescriptor
import com.intellij.openapi.options.colors.ColorSettingsPage
import io.h8.psi.idea.PsiCfgFileType
import javax.swing.Icon

class PsiCfgColorSettingsPage : ColorSettingsPage {
    override fun getDisplayName(): String = "Ψ (Psi)"

    override fun getIcon(): Icon = PsiCfgFileType.ICON

    override fun getHighlighter(): SyntaxHighlighter = PsiCfgSyntaxHighlighter()

    override fun getAttributeDescriptors(): Array<AttributesDescriptor> = DESCRIPTORS

    override fun getColorDescriptors(): Array<ColorDescriptor> = ColorDescriptor.EMPTY_ARRAY

    override fun getAdditionalHighlightingTagToDescriptorMap(): Map<String, TextAttributesKey> =
        mapOf(
            "subst" to PsiCfgColors.SUBSTITUTION,
            "path" to PsiCfgColors.SUBSTITUTION_PATH,
            "dot" to PsiCfgColors.DOT,
            "fmt" to PsiCfgColors.FORMATTER,
            "str" to PsiCfgColors.STRING,
            "esc" to PsiCfgColors.ESCAPE,
            "marker" to PsiCfgColors.MARKER,
            "dir" to PsiCfgColors.DIRECTIVE,
            "key" to PsiCfgColors.KEY,
            "op" to PsiCfgColors.OPERATOR,
            "paren" to PsiCfgColors.PARENTHESES,
        )

    override fun getDemoText(): String = """
        /** The server, as the application reads it */
        server:
          host: example.com
          port: 8080
          url: jdbc:<subst>${'$'}.</subst><path>host</path>/db
          tls { enabled: true, protocols: [TLSv1.2, TLSv1.3] }

        // dotted keys, tags, null and replacing
        pool.size: @int 10
        pool.timeout := null
        pool.password: !"changeme"
        greeting: "Hello,<esc>\t</esc>world <subst>{${'$'}</subst><path>server</path><dot>.</dot><path>host</path><subst>}</subst>"
        hosts: "<subst>{${'$'}</subst><path>pool</path><dot>.</dot><path>hosts</path><subst>; </subst><fmt>join</fmt><subst>(</subst><str>", "</str><subst>) ~> </subst><fmt>upper</fmt><subst>}</subst>"
        logs: "<subst>{</subst><dir>#env</dir><paren>(</paren><key>name</key><op>:</op> <str>"LOGS"</str><paren>)</paren><subst>}</subst>/app.log"
        pattern: '^\d+"${'$'}'
        banner: ""${'"'}<marker>< +; </marker><fmt>trim</fmt>
          Welcome to <subst>{${'$'}</subst><path>server</path><dot>.</dot><path>host</path><subst>}</subst>.
          ""${'"'}

        /* comments /* nest */ */
        #include(file: "local", optional: true)*
        defaults:
          - ${'$'}<path>base</path>*
          - name: first
            weight: 1
    """.trimIndent()

    companion object {
        private val DESCRIPTORS = arrayOf(
            AttributesDescriptor("Key", PsiCfgColors.KEY),
            AttributesDescriptor("Values//Unquoted scalar", PsiCfgColors.SCALAR),
            AttributesDescriptor("Values//String", PsiCfgColors.STRING),
            AttributesDescriptor("Values//null", PsiCfgColors.NULL),
            AttributesDescriptor("Values//Escape", PsiCfgColors.ESCAPE),
            AttributesDescriptor("Values//Block marker", PsiCfgColors.MARKER),
            AttributesDescriptor("Substitution//Delimiters (\$ {\$ ? ; } and a call's { })", PsiCfgColors.SUBSTITUTION),
            AttributesDescriptor("Substitution//Path", PsiCfgColors.SUBSTITUTION_PATH),
            AttributesDescriptor("Substitution//Formatter", PsiCfgColors.FORMATTER),
            AttributesDescriptor("Tag", PsiCfgColors.TAG),
            AttributesDescriptor("Secret (!)", PsiCfgColors.SECRET),
            AttributesDescriptor("Directive", PsiCfgColors.DIRECTIVE),
            AttributesDescriptor("Spread (*)", PsiCfgColors.SPREAD),
            AttributesDescriptor("Punctuation//Operator (: := -)", PsiCfgColors.OPERATOR),
            AttributesDescriptor("Punctuation//Dot", PsiCfgColors.DOT),
            AttributesDescriptor("Punctuation//Comma", PsiCfgColors.COMMA),
            AttributesDescriptor("Punctuation//Braces", PsiCfgColors.BRACES),
            AttributesDescriptor("Punctuation//Brackets", PsiCfgColors.BRACKETS),
            AttributesDescriptor("Punctuation//Parentheses", PsiCfgColors.PARENTHESES),
            AttributesDescriptor("Comments//Line comment", PsiCfgColors.LINE_COMMENT),
            AttributesDescriptor("Comments//Block comment", PsiCfgColors.BLOCK_COMMENT),
            AttributesDescriptor("Comments//Doc comment", PsiCfgColors.DOC_COMMENT),
            AttributesDescriptor("Bad character", PsiCfgColors.BAD_CHARACTER),
        )
    }
}
