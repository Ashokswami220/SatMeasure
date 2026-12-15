package com.pixxelight.satmeasure.di

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import com.pixxelight.satmeasure.data.pdf.PdfExporter
import com.pixxelight.satmeasure.data.places.PlacesRepository
import com.pixxelight.satmeasure.data.places.SearchHistoryStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    private const val FUNCTIONS_REGION = "asia-south2"

    @Provides
    @Singleton
    fun provideFirebaseAuth(): FirebaseAuth = FirebaseAuth.getInstance()

    @Provides
    @Singleton
    fun provideFirebaseFirestore(): FirebaseFirestore = FirebaseFirestore.getInstance()

    @Provides
    @Singleton
    fun provideFirebaseFunctions(): FirebaseFunctions =
        FirebaseFunctions.getInstance(FUNCTIONS_REGION)

    @Provides
    @Singleton
    fun providePlacesRepository(@ApplicationContext context: Context): PlacesRepository =
        PlacesRepository(context)

    @Provides
    @Singleton
    fun provideSearchHistoryStore(@ApplicationContext context: Context): SearchHistoryStore =
        SearchHistoryStore(context)

    @Provides
    @Singleton
    fun providePdfExporter(): PdfExporter = PdfExporter()
}
