package net.primal.android.notes.translation.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import net.primal.android.notes.translation.AospNoteTranslator
import net.primal.android.notes.translation.NoteTranslator

@Module
@InstallIn(SingletonComponent::class)
internal abstract class NoteTranslationModule {

    @Binds
    abstract fun bindNoteTranslator(aospNoteTranslator: AospNoteTranslator): NoteTranslator
}
