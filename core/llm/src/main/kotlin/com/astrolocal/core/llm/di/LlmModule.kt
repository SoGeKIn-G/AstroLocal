package com.astrolocal.core.llm.di

import com.astrolocal.core.llm.AdaptiveNarrator
import com.astrolocal.core.llm.EmptyRuleIndex
import com.astrolocal.core.llm.LanguageModel
import com.astrolocal.core.llm.LlmNarrator
import com.astrolocal.core.llm.MediaPipeLanguageModel
import com.astrolocal.core.llm.Narrator
import com.astrolocal.core.llm.PromptBuilder
import com.astrolocal.core.llm.RuleIndex
import com.astrolocal.core.llm.TemplateNarrator
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object LlmModule {

    @Provides
    @Singleton
    fun provideLanguageModel(model: MediaPipeLanguageModel): LanguageModel = model

    @Provides
    @Singleton
    fun provideRuleIndex(): RuleIndex = EmptyRuleIndex

    @Provides
    fun providePromptBuilder(): PromptBuilder = PromptBuilder()

    /**
     * The narrator the whole app talks to.
     *
     * Whether a reading is written by the on-device model or by templates is decided per
     * request, not at startup, so installing a model takes effect immediately and losing one
     * degrades without a restart.
     */
    @Provides
    @Singleton
    fun provideNarrator(
        mediaPipe: MediaPipeLanguageModel,
        promptBuilder: PromptBuilder,
        ruleIndex: RuleIndex,
    ): Narrator = AdaptiveNarrator(
        llm = LlmNarrator(mediaPipe, promptBuilder, ruleIndex),
        template = TemplateNarrator(),
        isModelReady = mediaPipe::isAvailable,
    )
}
