package io.github.rayanekch.matoub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rayanekch.matoub.data.Library

private const val REPO_ISSUES_URL = "https://github.com/RayaneKch/matoub-player/issues"

private data class AboutData(
    val stats: List<Pair<String, String>>,
    val perYear: List<Pair<Int, Int>>,
    val maxYear: Int,
)

@Composable
private fun ProseParagraph(text: String) {
    val p = LocalAppColors.current
    Text(
        text = text,
        color = p.fg.copy(alpha = 0.86f),
        fontSize = 15.sp,
        lineHeight = 24.sp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
    )
}

@Composable
private fun ProseHeading(text: String) {
    val p = LocalAppColors.current
    Text(
        text = text,
        color = p.fg,
        fontSize = 21.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.2).sp,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 6.dp),
    )
}

@Composable
fun AboutScreen(library: Library, onOpenArtist: () -> Unit) {
    val p = LocalAppColors.current
    val context = LocalContext.current

    val data = remember(library) {
        val songs = library.songs
        val years = library.albums.map { it.year }.filter { it > 0 }.distinct().sorted()
        val perYear = years.map { y ->
            y to library.albums.filter { it.year == y }.sumOf { it.songIds.size }
        }
        val lines = songs.sumOf { it.lyricLines.size }
        val words = songs.sumOf { song -> song.lyrics.split(Regex("\\s+")).count { it.isNotBlank() } }
        val synced = songs.count { it.synced.isNotEmpty() }
        val playable = songs.count { it.audio.isNotBlank() }
        val span = if (years.isNotEmpty()) "${years.first()}–${years.last()}" else "—"
        AboutData(
            stats = listOf(
                library.albums.size.toString() to "albums",
                songs.size.toString() to "chansons",
                span to "années couvertes",
                synced.toString() to "avec paroles synchronisées",
                playable.toString() to "chansons écoutables",
                "%,d".format(lines).replace(',', ' ') to "lignes de paroles",
                "%,d".format(words).replace(',', ' ') to "mots",
            ),
            perYear = perYear,
            maxYear = perYear.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1,
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(p.bg),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        item(key = "hero") {
            HeroHeader(
                kind = "À propos",
                title = "À propos de ce projet",
                meta = "Une collection ouverte des paroles de Matoub Lounès, avec un lecteur qui les suit.",
            )
        }

        item(key = "stats") {
            BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                val columns = if (maxWidth >= 700.dp) 4 else 2
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    data.stats.chunked(columns).forEach { rowStats ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowStats.forEach { (value, label) ->
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(p.elev)
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                ) {
                                    Text(
                                        text = value,
                                        color = p.fg,
                                        fontSize = 25.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = (-0.4).sp,
                                        maxLines = 1,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = label,
                                        color = p.muted,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                    )
                                }
                            }
                            repeat(columns - rowStats.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }

        item(key = "bars-head") {
            ProseHeading("Chansons par année")
        }
        item(key = "bars") {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                data.perYear.forEach { (year, count) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = year.toString(),
                            color = p.muted,
                            fontSize = 13.sp,
                            modifier = Modifier.width(44.dp),
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(10.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(p.elev),
                        ) {
                            val fraction = (count.toFloat() / data.maxYear.toFloat()).coerceIn(0.02f, 1f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(p.accent),
                            )
                        }
                        Text(
                            text = count.toString(),
                            color = p.muted,
                            fontSize = 13.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.End,
                            modifier = Modifier.width(32.dp),
                        )
                    }
                }
            }
        }

        item(key = "how-head") {
            ProseHeading("Comment ça marche")
        }
        item(key = "how-p") {
            ProseParagraph(
                "Chaque chanson a ses paroles en texte simple (.txt) et ses paroles synchronisées (.lrc). " +
                    "L’audio est diffusé depuis l’Internet Archive ; rien n’est hébergé ici. Vous pouvez " +
                    "rechercher des titres et des paroles (l’orthographe kabyle simplifiée, comme « ahlili » " +
                    "pour « aḥlili », fonctionne), télécharger les paroles d’une chanson ou d’un album, et " +
                    "écouter chaque album avec le lecteur.",
            )
        }
        item(key = "how-link") {
            Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                TextLink("Lire la biographie de Matoub Lounès", onOpenArtist)
            }
        }

        item(key = "fix-head") {
            ProseHeading("Corriger une parole ou une synchronisation")
        }
        item(key = "fix-p") {
            ProseParagraph(
                "Vous avez repéré une faute, une orthographe à revoir, ou des paroles en avance ou en retard ? " +
                    "Ouvrez une issue avec le titre de la chanson et la correction, ou envoyez une pull request " +
                    "qui modifie directement le fichier. Les paroles sont dans " +
                    "plain lyrics/<année> - <album>/<chanson>.txt et les minutages dans " +
                    "synced lyrics/…/<chanson>.lrc. Le site se reconstruit automatiquement après chaque modification.",
            )
        }
        item(key = "fix-link") {
            Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                TextLink("Ouvrir une issue sur GitHub", { openUrl(context, REPO_ISSUES_URL) })
            }
        }

        item(key = "rights-head") {
            ProseHeading("Droits")
        }
        item(key = "rights-p") {
            ProseParagraph(
                "Les paroles sont © Matoub Lounès et ses ayants droit. Elles sont conservées ici à des fins " +
                    "culturelles et éducatives. Si vous êtes ayants droit et souhaitez le retrait d’un contenu, " +
                    "ouvrez une issue et il sera retiré.",
            )
        }
        item(key = "rights-link") {
            Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                TextLink("Ouvrir une issue sur GitHub", { openUrl(context, REPO_ISSUES_URL) })
            }
        }
    }
}
