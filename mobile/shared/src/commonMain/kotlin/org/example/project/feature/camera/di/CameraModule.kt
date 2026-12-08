package org.example.project.feature.camera.di

import org.example.project.feature.camera.data.network.PhotoUploadApi
import org.example.project.feature.camera.data.network.PhotoUploadConfig
import org.example.project.feature.camera.data.repository.PhotoRepositoryImpl
import org.example.project.feature.camera.domain.repository.PhotoRepository
import org.example.project.feature.camera.domain.usecase.UploadPhotoUseCase
import org.example.project.feature.camera.domain.usecase.GetModelsUseCase
import org.example.project.feature.camera.presentation.CameraViewModel
import org.example.project.feature.camera.presentation.helpers.PhotoCropper
import org.example.project.feature.camera.presentation.helpers.PlatformPhotoCropper
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val cameraModule = module {
    single {
        PhotoUploadConfig(
            guestUploadPath = "/predict",
            authenticatedUploadPath = "/recognitions",
            multipartFieldName = "image",
        )
    }
    single { PhotoUploadApi(client = get(), apiConfig = get(), config = get()) }
    single<PhotoRepository> {
        PhotoRepositoryImpl(
            api = get(),
            config = get(),
            authSessionStore = get(),
        )
    }
    factory { UploadPhotoUseCase(get()) }
    factory { GetModelsUseCase(get()) }
    single<PhotoCropper> { PlatformPhotoCropper }
    viewModelOf(::CameraViewModel)
}
