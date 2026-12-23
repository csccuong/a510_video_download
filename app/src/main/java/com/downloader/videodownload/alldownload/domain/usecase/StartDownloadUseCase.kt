package com.downloader.videodownload.alldownload.domain.usecase

import com.downloader.videodownload.alldownload.domain.model.DownloadItem
import com.downloader.videodownload.alldownload.domain.model.DownloadStatus
import com.downloader.videodownload.alldownload.domain.repository.DownloadRepository
import javax.inject.Inject

class StartDownloadUseCase @Inject constructor(
    private val repository: DownloadRepository
) {
    suspend operator fun invoke(
        url: String,
        title: String,
        fileSize: Long,
        thumbnailUrl: String? = null
    ): Long {
        val downloadItem = DownloadItem(
            url = url,
            title = title,
            fileSize = fileSize,
            thumbnailPath = thumbnailUrl,
            status = DownloadStatus.DOWNLOADING
        )
        return repository.insertDownload(downloadItem)
    }
}
