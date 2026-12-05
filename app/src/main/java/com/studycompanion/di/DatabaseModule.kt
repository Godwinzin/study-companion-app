package com.studycompanion.di

import android.content.Context
import androidx.room.Room
import com.studycompanion.data.local.MIGRATION_1_2
import com.studycompanion.data.local.MIGRATION_2_3
import com.studycompanion.data.local.MIGRATION_3_4
import com.studycompanion.data.local.MIGRATION_4_5
import com.studycompanion.data.local.MIGRATION_5_6
import com.studycompanion.data.local.StudyDatabase
import com.studycompanion.data.local.dao.AssessmentDao
import com.studycompanion.data.local.dao.BookDao
import com.studycompanion.data.local.dao.FocusSessionDao
import com.studycompanion.data.local.dao.ReadingLogDao
import com.studycompanion.data.local.dao.ReminderDao
import com.studycompanion.data.local.dao.StudySessionDao
import com.studycompanion.data.local.dao.SubjectDao
import com.studycompanion.data.local.dao.TopicDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import com.studycompanion.data.local.dao.NoteDao
import com.studycompanion.data.local.MIGRATION_6_7
import com.studycompanion.data.local.MIGRATION_7_8
import com.studycompanion.data.local.dao.TagDao
import com.studycompanion.data.local.MIGRATION_8_9
import com.studycompanion.data.local.dao.FlashcardDao
import com.studycompanion.data.local.MIGRATION_9_10
import com.studycompanion.data.local.MIGRATION_10_11
import com.studycompanion.data.local.MIGRATION_11_12
import com.studycompanion.data.local.MIGRATION_12_13
import com.studycompanion.data.local.MIGRATION_13_14
import com.studycompanion.data.local.MIGRATION_14_15
import com.studycompanion.data.local.dao.AppNotificationDao
import com.studycompanion.data.local.dao.QuizDao
import com.studycompanion.data.local.dao.CountdownDao
import com.studycompanion.data.local.MIGRATION_15_16
import com.studycompanion.data.local.dao.DocumentDao

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): StudyDatabase =
        Room.databaseBuilder(context, StudyDatabase::class.java, "study_companion.db")
            .addMigrations(
                MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11,
                MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15,MIGRATION_15_16
            )
            .build()

    @Provides fun provideSubjectDao(db: StudyDatabase): SubjectDao = db.subjectDao()
    @Provides fun provideTopicDao(db: StudyDatabase): TopicDao = db.topicDao()
    @Provides fun provideReminderDao(db: StudyDatabase): ReminderDao = db.reminderDao()
    @Provides fun provideStudySessionDao(db: StudyDatabase): StudySessionDao = db.studySessionDao()
    @Provides fun provideFocusSessionDao(db: StudyDatabase): FocusSessionDao = db.focusSessionDao()
    @Provides fun provideAssessmentDao(db: StudyDatabase): AssessmentDao = db.assessmentDao()
    @Provides fun provideBookDao(db: StudyDatabase): BookDao = db.bookDao()
    @Provides fun provideReadingLogDao(db: StudyDatabase): ReadingLogDao = db.readingLogDao()
    @Provides fun provideNoteDao(db: StudyDatabase): NoteDao = db.noteDao()
    @Provides fun provideTagDao(db: StudyDatabase): TagDao = db.tagDao()
    @Provides fun provideFlashcardDao(db: StudyDatabase): FlashcardDao = db.flashcardDao()
    @Provides fun provideCountdownDao(db: StudyDatabase): CountdownDao = db.countdownDao()
    @Provides fun provideQuizDao(db: StudyDatabase): QuizDao = db.quizDao()
    @Provides fun provideAppNotificationDao(db: StudyDatabase): AppNotificationDao = db.appNotificationDao()
    @Provides fun provideDocumentDao(db: StudyDatabase): DocumentDao = db.documentDao()
}
