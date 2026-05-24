package com.secure.nfc.di

import android.content.Context
import com.secure.nfc.data.NfcManager
import com.secure.nfc.data.handler.api.NfcTagHandler
import com.secure.nfc.data.handler.impl.NdefTagHandler
import com.secure.nfc.data.handler.impl.RawTagHandler
import com.secure.nfc.data.repo.NfcRepositoryImpl
import com.secure.nfc.domain.repo.NfcRepository
import com.secure.nfc.domain.usecase.ParseNfcIntentUseCase
import com.secure.nfc.domain.usecase.WriteNfcTextUseCase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlin.jvm.JvmSuppressWildcards

@Module
@InstallIn(SingletonComponent::class)
object NfcModule {

    @Provides
    @Singleton
    fun provideNfcManager(@ApplicationContext context: Context): NfcManager =
        NfcManager.getInstance(context)

    @Provides
    @Singleton
    fun provideHandlers(): List<@JvmSuppressWildcards NfcTagHandler> = listOf(
        NdefTagHandler(),
        RawTagHandler()
    )

    @Provides
    @Singleton
    fun provideRepository(
        nfcManager: NfcManager,
        handlers: List<@JvmSuppressWildcards NfcTagHandler>
    ): NfcRepository = NfcRepositoryImpl(nfcManager, handlers)

    @Provides
    @Singleton
    fun provideParseNfcIntentUseCase(repository: NfcRepository): ParseNfcIntentUseCase =
        ParseNfcIntentUseCase(repository)

    @Provides
    @Singleton
    fun provideWriteNfcTextUseCase(repository: NfcRepository): WriteNfcTextUseCase =
        WriteNfcTextUseCase(repository)
}
