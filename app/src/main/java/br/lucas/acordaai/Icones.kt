package br.lucas.acordaai

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

private fun icone(nome: String, d: String): ImageVector =
    ImageVector.Builder(nome, 24.dp, 24.dp, 24f, 24f)
        .addPath(pathData = addPathNodes(d), pathFillType = PathFillType.EvenOdd, fill = SolidColor(Color.Black))
        .build()

object Icones {
    val Livro: ImageVector by lazy {
        icone(
            "livro",
            "M2,5.5 C2,4.7 2.7,4 3.5,4 H9 C10.7,4 12,5.3 12,7 V20 C12,19 11.2,18.2 10.2,18.2 H3.5 C2.7,18.2 2,17.5 2,16.7 Z " +
                "M22,5.5 C22,4.7 21.3,4 20.5,4 H15 C13.3,4 12,5.3 12,7 V20 C12,19 12.8,18.2 13.8,18.2 H20.5 C21.3,18.2 22,17.5 22,16.7 Z"
        )
    }
    val Controle: ImageVector by lazy {
        icone(
            "controle",
            "M7,6 H17 C19.8,6 22,8.2 22,11 L22.6,16.5 C22.8,18.4 21.3,20 19.4,20 C18.3,20 17.3,19.4 16.8,18.4 L15.8,16.5 H8.2 L7.2,18.4 C6.7,19.4 5.7,20 4.6,20 C2.7,20 1.2,18.4 1.4,16.5 L2,11 C2,8.2 4.2,6 7,6 Z " +
                "M6,9.5 H7.6 V11.1 H9.2 V12.7 H7.6 V14.3 H6 V12.7 H4.4 V11.1 H6 Z " +
                "M16.5,10.2 A1.1,1.1 0 1,0 16.51,10.2 Z M18.6,12.3 A1.1,1.1 0 1,0 18.61,12.3 Z"
        )
    }
    val Voltar: ImageVector by lazy {
        icone("voltar", "M20,11 H7.8 L13.4,5.4 L12,4 L4,12 L12,20 L13.4,18.6 L7.8,13 H20 Z")
    }
}
