package com.foodgo.app.di

import android.content.Context
import androidx.room.Room
import com.foodgo.app.BuildConfig
import com.foodgo.app.data.local.FoodGoDatabase
import com.foodgo.app.data.remote.FoodGoApi
import com.foodgo.app.data.remote.TokenStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import javax.inject.Singleton

@Module @InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton fun database(@ApplicationContext c:Context)=Room.databaseBuilder(c,FoodGoDatabase::class.java,"foodgo.db").fallbackToDestructiveMigration().build()
    @Provides fun dao(db:FoodGoDatabase)=db.foodGoDao()
    @Provides @Singleton fun http(store:TokenStore):OkHttpClient {
        val log=HttpLoggingInterceptor().apply{level=if(BuildConfig.DEBUG)HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE}
        return OkHttpClient.Builder().addInterceptor{chain->
            val request=chain.request().newBuilder().apply{store.token?.let{header("Authorization","Bearer $it")}}.build()
            chain.proceed(request)
        }.addInterceptor(log).build()
    }
    @Provides @Singleton fun api(client:OkHttpClient):FoodGoApi=Retrofit.Builder().baseUrl(BuildConfig.API_BASE_URL).client(client).addConverterFactory(GsonConverterFactory.create()).build().create(FoodGoApi::class.java)
}
