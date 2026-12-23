package com.downloader.videodownload.alldownload.domain.usecase

import com.downloader.videodownload.alldownload.domain.repository.DownloadRepository
import javax.inject.Inject

class DeleteDownloadUseCase @Inject constructor(
    private val repository: DownloadRepository
) {
    suspend operator fun invoke(id: Long) {
        repository.deleteDownload(id)
    }
}
