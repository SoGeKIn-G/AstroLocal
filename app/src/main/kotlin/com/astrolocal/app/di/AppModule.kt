package com.astrolocal.app.di

import com.astrolocal.core.ephemeris.ChartCalculator
import com.astrolocal.core.ephemeris.EphemerisProvider
import com.astrolocal.core.ephemeris.builtin.BuiltInEphemerisProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    /**
     * The one place a concrete ephemeris is chosen.
     *
     * The built-in provider carries no third-party licence, which is why it is the default.
     * Swapping in Swiss Ephemeris for arcsecond accuracy — and accepting its AGPL-or-paid
     * terms — is a one-line change here; nothing else in the app knows the difference.
     */
    @Provides
    @Singleton
    fun provideEphemerisProvider(): EphemerisProvider = BuiltInEphemerisProvider()

    @Provides
    @Singleton
    fun provideChartCalculator(provider: EphemerisProvider): ChartCalculator =
        ChartCalculator(provider)
}
