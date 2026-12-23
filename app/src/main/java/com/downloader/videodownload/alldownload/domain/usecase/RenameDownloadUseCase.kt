package com.downloader.videodownload.alldownload.domain.usecase

import com.downloader.videodownload.alldownload.domain.model.DownloadItem
import com.downloader.videodownload.alldownload.domain.repository.DownloadRepository
import javax.inject.Inject

class RenameDownloadUseCase @Inject constructor(
    private val repository: DownloadRepository
) {
    suspend operator fun invoke(item: DownloadItem, newTitle: String) {
        val updated = item.copy(title = newTitle)
        repository.updateDownload(updated)
    }
}
