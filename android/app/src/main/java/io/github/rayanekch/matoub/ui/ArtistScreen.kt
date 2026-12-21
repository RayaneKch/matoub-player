package io.github.rayanekch.matoub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rayanekch.matoub.data.Exports
import io.github.rayanekch.matoub.data.Library

private val BIO_PARAGRAPHS = listOf(
    "Matoub Lounès (en kabyle : Lwennas Meɛṭub), né le 24 janvier 1956 à Taourirt Moussa, dans la commune d’Aït Douala en Kabylie (Algérie), et assassiné le 25 juin 1998 à Thala Bounane, est un chanteur, auteur-compositeur-interprète, musicien et poète algérien d’expression kabyle.",
    "Lounès Matoub naît en pleine guerre d’indépendance, dans un village du Djurdjura. Son père, parti travailler en France, est longtemps absent ; l’enfant grandit auprès de sa mère Aldjia, de sa grand-mère et de sa sœur Malika. Ce sont les veillées, les chants de travail et les contes transmis par les femmes de la maison qui l’éveillent à la poésie kabyle. Enfant, il fabrique une guitare de fortune avec un bidon et des fils de pêche, puis s’essaie aux airs populaires de la région. À l’école, il supporte mal la discipline et une scolarisation qui fait peu de place à sa langue maternelle ; la découverte de Jugurtha, le roi numide conduit prisonnier à Rome, nourrit très tôt chez lui un sentiment d’injustice. Il quitte les bancs et se forme seul, nourri par les anciens du village et par les textes qu’il retient.",
    "En 1972, son père lui rapporte un mandole depuis Paris. Matoub apprend l’instrument à l’oreille, se produit dans les fêtes et les mariages de la région puis, après son service national à Oran, gagne la France, où il chante dans les cafés de l’émigration kabyle. Idir, qui prête sa voix au titre d’ouverture, l’aide à enregistrer son premier album, « Ay Izem » (Ô lion), paru en 1978 chez Azwaw : à vingt-deux ans, Matoub s’impose déjà parmi les voix montantes de la chanson kabyle. Les albums se succèdent ensuite à un rythme soutenu, dessinant une œuvre où l’amour, l’exil et la satire politique avancent ensemble.",
    "Le Printemps berbère de 1980 marque un tournant. Depuis la France, Matoub soutient le mouvement qui réclame la reconnaissance de la langue et de l’identité amazighes, et fait de ce combat l’un des siens sur scène. Les chansons de 1981, dont « Yeḥzen Lwad Aɛisi », reviennent sur ces événements. Écarté des ondes officielles, il continue de chanter la démocratie, la laïcité et la liberté d’expression, et devient pour toute une génération la voix d’une culture que l’État algérien entendait faire taire.",
    "En octobre 1988, alors qu’il accompagne des étudiants qui distribuent des tracts appelant au calme, Matoub est pris pour cible par des gendarmes et reçoit plusieurs balles. Il survit, mais subit quatorze opérations en dix-huit mois et en garde un handicap permanent. Paraît en 1989 « L’ironie du sort », qui porte la trace de cette épreuve comme de son refus de se taire. En août 1990, il est de nouveau blessé par arme blanche dans l’enceinte de la gendarmerie d’Aït Douala.",
    "Le 25 septembre 1994, il est enlevé dans un café des environs de Tizi Ouzou par un groupe armé qui le retient une quinzaine de jours dans le maquis et le condamne à mort au terme d’un procès improvisé, lui reprochant ses chansons et son engagement pour la liberté de conscience. La mobilisation de la Kabylie et de la diaspora obtient sa libération le 10 octobre. Sommé de ne plus chanter, il refuse et remonte sur scène : le 28 janvier 1995, il donne deux concerts le même jour au Zénith de Paris, une première pour la salle. Le 6 décembre 1994, Danielle Mitterrand lui avait remis le Prix de la Mémoire à Paris. En 1995, il publie son autobiographie, « Rebelle » (éditions Stock), reçoit en mars le Prix de la liberté d’expression au Québec, participe en Italie à la marche des rameaux pour l’abolition de la peine de mort et se voit décerner en décembre le prix Tahar-Djaout ; l’année suivante, il témoigne à Rome devant le congrès italien et fait chanter sa mère sur l’album « Tiɣṛi n Yemma ».",
    "Le 25 juin 1998, sur la route de Tizi Ouzou à Aït Douala, sa voiture tombe dans une embuscade à Thala Bounane : Matoub est tué, son épouse Nadia et ses deux belles-sœurs sont grièvement blessées. Les funérailles, le 28 juin à Taourirt Moussa, rassemblent une foule immense. Les circonstances du crime n’ont jamais été établies : la version officielle l’attribue au GIA, tandis que sa famille et une grande partie de l’opinion kabyle réclament la vérité. Quelques semaines plus tard paraît « Lettre ouverte aux… », son dernier album. Sa tombe, dans la demeure familiale, est devenue un lieu de recueillement.",
    "Figure majeure de la chanson kabyle, Matoub Lounès laisse une œuvre qui mêle l’intime, la satire, la mémoire historique et la critique des pouvoirs. Son influence dépasse la Kabylie : elle accompagne les mouvements amazighs d’Afrique du Nord et nourrit, chez les nouvelles générations, une réflexion sur la langue, l’identité et la liberté de conscience. Sa trajectoire a inspiré livres, témoignages, travaux universitaires et reprises, en Algérie comme dans la diaspora.",
)

private val FACTS = listOf(
    "Naissance" to "24 janvier 1956\nTaourirt Moussa, Aït Douala, Kabylie, Algérie",
    "Décès" to "25 juin 1998 (42 ans)\nThala Bounane, Algérie",
    "Nationalité" to "algérienne",
    "Langue" to "kabyle",
    "Métiers" to "chanteur, auteur-compositeur-interprète, musicien, poète",
)

private val TIMELINE = listOf(
    "1956" to "Naissance à Taourirt Moussa, en Kabylie.",
    "1972" to "Son père lui rapporte un mandole de Paris.",
    "1978" to "Premier album, « Ay Izem », enregistré avec l’aide d’Idir.",
    "1980" to "Le Printemps berbère éclate ; il en soutient les revendications depuis la France.",
    "Oct. 1988" to "Grièvement blessé par balles ; quatorze opérations en dix-huit mois.",
    "1989" to "« L’ironie du sort » ; transfert en France le 29 mars.",
    "1994" to "Enlevé le 25 septembre, libéré le 10 octobre après une mobilisation populaire.",
    "6 déc. 1994" to "Prix de la Mémoire remis par Danielle Mitterrand à Paris.",
    "28 janv. 1995" to "« Rebelle » (Stock) et deux concerts le même jour au Zénith de Paris.",
    "Mars 1995" to "Prix de la liberté d’expression au Québec.",
    "1995" to "Marche des rameaux en Italie pour l’abolition de la peine de mort ; prix Tahar-Djaout en décembre.",
    "1996" to "Témoignage à Rome devant le congrès italien ; « Tiɣṛi n Yemma », où chante sa mère.",
    "17 janv. 1998" to "Dernier concert au Zénith de Paris.",
    "25 juin 1998" to "Assassinat à Thala Bounane ; funérailles le 28 juin à Taourirt Moussa.",
)

private val EXTERNAL_LINKS = listOf(
    "https://fr.wikipedia.org/wiki/Loun%C3%A8s_Matoub" to "Wikipédia en français",
    "https://en.wikipedia.org/wiki/Loun%C3%A8s_Matoub" to "Wikipédia en anglais",
    "https://kab.wikipedia.org/wiki/Lwennas_Me%C9%9B%E1%B9%ADub" to "Wikipédia en kabyle",
    "https://www.discogs.com/artist/1576157" to "Discogs",
    "https://genius.com/artists/Matoub-lounes" to "Genius",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArtistScreen(library: Library, onOpenAlbum: (Int) -> Unit) {
    val p = LocalAppColors.current
    val context = LocalContext.current
    val albums = remember(library) {
        library.albums.sortedWith(compareBy({ it.year }, { it.id }))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(p.bg),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        item(key = "hero") {
            HeroHeader(
                kind = "L’artiste",
                title = Exports.ARTIST,
                meta = "Chanteur, auteur-compositeur-interprète et poète kabyle · 1956–1998",
            )
        }

        items(BIO_PARAGRAPHS, key = { "bio-${it.take(24)}" }) { paragraph ->
            Text(
                text = paragraph,
                color = p.fg.copy(alpha = 0.88f),
                fontSize = 15.sp,
                lineHeight = 24.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
            )
        }

        item(key = "bio-site") {
            Text(
                text = "Sur ce site, retrouvez sa discographie : ${albumCountLabel(library.albums.size)} et " +
                    "${songCountLabelSite(library.songs.size)}, avec les paroles en kabyle, leur synchronisation " +
                    "et un lecteur pour les écouter en streaming.",
                color = p.fg.copy(alpha = 0.88f),
                fontSize = 15.sp,
                lineHeight = 24.sp,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 7.dp, bottom = 14.dp),
            )
        }

        item(key = "facts") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(p.elev)
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                FACTS.forEach { (label, value) ->
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = label,
                            color = p.muted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(106.dp).padding(top = 1.dp),
                        )
                        Text(
                            text = value,
                            color = p.fg,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        item(key = "timeline-head") {
            Text(
                text = "Repères chronologiques",
                color = p.fg,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.3).sp,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp),
            )
        }
        items(TIMELINE, key = { "tl-${it.first}" }) { (year, text) ->
            Column(Modifier.padding(horizontal = 16.dp)) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(p.line))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = year,
                        color = p.fg,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(104.dp),
                    )
                    Text(
                        text = text,
                        color = p.muted,
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item(key = "disco-head") {
            Text(
                text = "Discographie",
                color = p.fg,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.3).sp,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 8.dp),
            )
        }
        items(albums, key = { "disco-${it.id}" }) { album ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 3.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(p.elev)
                    .clickable(role = Role.Button) { onOpenAlbum(album.id) }
                    .padding(7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Cover(
                    url = album.cover,
                    modifier = Modifier.size(48.dp),
                    cornerRadius = 6.dp,
                    contentDescription = "Pochette de ${album.title}",
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = album.title,
                        color = p.fg,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                    Text(
                        text = buildString {
                            if (album.year > 0) append("${album.year} · ")
                            append(songCountLabelSite(album.songIds.size))
                            append(" · ")
                            append(fmtTotal(library.albumDurationSec(album)))
                        },
                        color = p.muted,
                        fontSize = 12.sp,
                        maxLines = 1,
                    )
                }
            }
        }

        item(key = "links-head") {
            Text(
                text = "Pour aller plus loin",
                color = p.fg,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.3).sp,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp),
            )
        }
        item(key = "links") {
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                EXTERNAL_LINKS.forEach { (url, label) ->
                    SmallToolButton(
                        text = label,
                        onClick = { openUrl(context, url) },
                        icon = Icons.Filled.OpenInNew,
                    )
                }
            }
        }
    }
}
