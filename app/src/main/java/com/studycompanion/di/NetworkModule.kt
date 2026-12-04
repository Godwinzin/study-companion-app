package com.studycompanion.di

import com.squareup.moshi.Moshi
import com.studycompanion.BuildConfig
import com.studycompanion.data.remote.StudyApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideMoshi(): Moshi = Moshi.Builder().build()

    @Provides
    @Singleton
    fun provideOkHttp(): OkHttpClient = OkHttpClient.Builder()
        // Adds the secret to every request. There is deliberately no logging
        // interceptor, so the secret never ends up in Logcat.
        .addInterceptor { chain ->
            chain.proceed(
                chain.request().newBuilder()
                    .header("X-App-Secret", BuildConfig.APP_SECRET)
                    .build()
            )
        }
        // A sleeping Render server needs 30 to 60 seconds to wake, and an AI
        // answer can take another 20 or more, so these are much longer than usual.
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .callTimeout(120, TimeUnit.SECONDS)
        .build()

    @Provides
    @Singleton
    fun provideApi(client: OkHttpClient, moshi: Moshi): StudyApi {
        // Retrofit crashes on an empty address or one without a trailing slash,
        // so fix both here. A blank address makes calls fail cleanly instead.
        val base = BuildConfig.API_BASE_URL.trim().trimEnd('/')
            .ifEmpty { "http://localhost" } + "/"

        return Retrofit.Builder()
            .baseUrl(base)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(StudyApi::class.java)
    }
}