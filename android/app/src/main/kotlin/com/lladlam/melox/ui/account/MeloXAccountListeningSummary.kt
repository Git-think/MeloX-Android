package com.lladlam.melox.ui.account

import com.lladlam.melox.core.network.MeloXUserPlayRecord

internal data class AccountTopArtist(
    val name: String,
    val artistId: Long?,
    val playCount: Int,
    val trackCount: Int,
    val artworkUrl: String?,
)

internal data class AccountTopAlbum(
    val name: String,
    val albumId: Long?,
    val artistText: String,
    val playCount: Int,
    val trackCount: Int,
    val artworkUrl: String?,
)

internal data class AccountListeningOverview(
    val topTracks: List<MeloXUserPlayRecord>,
    val topArtists: List<AccountTopArtist>,
    val topAlbums: List<AccountTopAlbum>,
    val totalTracks: Int,
    val totalPlays: Int,
) {
    val isEmpty: Boolean
        get() = topTracks.isEmpty() && topArtists.isEmpty() && topAlbums.isEmpty()
}

private val artistSplitRegex = Regex("""\s*(?:/|、|,|，|&|;|；)\s*""")

internal fun buildAccountListeningOverview(
    records: List<MeloXUserPlayRecord>,
    maxTracks: Int = 4,
    maxArtists: Int = 6,
    maxAlbums: Int = 4,
): AccountListeningOverview {
    if (records.isEmpty()) {
        return AccountListeningOverview(
            topTracks = emptyList(),
            topArtists = emptyList(),
            topAlbums = emptyList(),
            totalTracks = 0,
            totalPlays = 0,
        )
    }

    val sorted = records.sortedByDescending { it.playCount }
    val topTracks = sorted.take(maxTracks)

    data class ArtistAcc(
        val name: String,
        var artistId: Long?,
        var plays: Int = 0,
        var tracks: Int = 0,
        var artworkUrl: String? = null,
    )

    val artistsMap = linkedMapOf<String, ArtistAcc>()
    sorted.forEach { record ->
        val weight = record.playCount.coerceAtLeast(1)
        val names = record.song.artists
            .split(artistSplitRegex)
            .map(String::trim)
            .filter(String::isNotBlank)
            .distinct()
        names.forEachIndexed { idx, name ->
            val key = name.lowercase()
            val acc = artistsMap.getOrPut(key) {
                ArtistAcc(
                    name = name,
                    artistId = if (idx == 0) record.song.artistId else null,
                    artworkUrl = record.song.artworkUrl,
                )
            }
            if (acc.artistId == null && idx == 0) acc.artistId = record.song.artistId
            if (acc.artworkUrl.isNullOrBlank()) acc.artworkUrl = record.song.artworkUrl
            acc.plays += weight
            acc.tracks += 1
        }
    }
    val topArtists = artistsMap.values
        .sortedWith(compareByDescending<ArtistAcc> { it.plays }.thenByDescending { it.tracks })
        .take(maxArtists)
        .map { AccountTopArtist(it.name, it.artistId, it.plays, it.tracks, it.artworkUrl) }

    data class AlbumAcc(
        val name: String,
        var albumId: Long?,
        val artistText: String,
        var plays: Int = 0,
        var tracks: Int = 0,
        var artworkUrl: String? = null,
    )

    val albumsMap = linkedMapOf<String, AlbumAcc>()
    sorted.forEach { record ->
        val albumName = record.song.album.trim()
        if (albumName.isBlank()) return@forEach
        val key = record.song.albumId?.let { "id:$it" } ?: "name:${albumName.lowercase()}"
        val weight = record.playCount.coerceAtLeast(1)
        val acc = albumsMap.getOrPut(key) {
            AlbumAcc(
                name = albumName,
                albumId = record.song.albumId,
                artistText = record.song.artists,
                artworkUrl = record.song.artworkUrl,
            )
        }
        if (acc.albumId == null) acc.albumId = record.song.albumId
        if (acc.artworkUrl.isNullOrBlank()) acc.artworkUrl = record.song.artworkUrl
        acc.plays += weight
        acc.tracks += 1
    }
    val topAlbums = albumsMap.values
        .sortedWith(compareByDescending<AlbumAcc> { it.plays }.thenByDescending { it.tracks })
        .take(maxAlbums)
        .map { AccountTopAlbum(it.name, it.albumId, it.artistText, it.plays, it.tracks, it.artworkUrl) }

    return AccountListeningOverview(
        topTracks = topTracks,
        topArtists = topArtists,
        topAlbums = topAlbums,
        totalTracks = sorted.size,
        totalPlays = sorted.sumOf { it.playCount.coerceAtLeast(0) },
    )
}
