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
        mapOf("subst" to PsiCfgColors.SUBSTITUTION, "esc" to PsiCfgColors.ESCAPE, "marker" to PsiCfgColors.MARKER)

    override fun getDemoText(): String = """
        /** The server, as the application reads it */
        server:
          host: example.com
          port: 8080
          url: jdbc:<subst>${'$'}{host}</subst>/db
          tls { enabled: true, protocols: [TLSv1.2, TLSv1.3] }

        // dotted keys, tags, null and replacing
        pool.size: @int 10
        pool.timeout := null
        greeting: "Hello,<esc>\t</esc>world <subst>${'$'}{server.host}</subst>"
        pattern: '^\d+"${'$'}'
        banner: ""${'"'}<marker>< +</marker>
          Welcome to <subst>${'$'}{server.host}</subst>.
          ""${'"'}

        /* comments /* nest */ */
        #include(file: "local", optional: true)*
        defaults:
          - ${'$'}base*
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
            AttributesDescriptor("Values//Substitution", PsiCfgColors.SUBSTITUTION),
            AttributesDescriptor("Values//Block marker", PsiCfgColors.MARKER),
            AttributesDescriptor("Tag", PsiCfgColors.TAG),
            AttributesDescriptor("Directive", PsiCfgColors.DIRECTIVE),
            AttributesDescriptor("Punctuation//Operator (: := * -)", PsiCfgColors.OPERATOR),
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
