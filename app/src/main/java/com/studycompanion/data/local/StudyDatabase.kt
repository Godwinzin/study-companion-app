package com.studycompanion.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.studycompanion.data.local.dao.AssessmentDao
import com.studycompanion.data.local.dao.BookDao
import com.studycompanion.data.local.dao.FocusSessionDao
import com.studycompanion.data.local.dao.ReadingLogDao
import com.studycompanion.data.local.dao.ReminderDao
import com.studycompanion.data.local.dao.StudySessionDao
import com.studycompanion.data.local.dao.SubjectDao
import com.studycompanion.data.local.dao.TopicDao
import com.studycompanion.data.local.entities.AssessmentEntity
import com.studycompanion.data.local.entities.BookEntity
import com.studycompanion.data.local.entities.FocusSessionEntity
import com.studycompanion.data.local.entities.ReadingLogEntity
import com.studycompanion.data.local.entities.ReminderEntity
import com.studycompanion.data.local.entities.StudySessionEntity
import com.studycompanion.data.local.entities.SubjectEntity
import com.studycompanion.data.local.entities.TopicEntity
import com.studycompanion.data.local.dao.NoteDao
import com.studycompanion.data.local.entities.NoteEntity
import com.studycompanion.data.local.dao.TagDao
import com.studycompanion.data.local.entities.NoteTagCrossRef
import com.studycompanion.data.local.entities.TagEntity
import com.studycompanion.data.local.dao.FlashcardDao
import com.studycompanion.data.local.dao.CountdownDao
import com.studycompanion.data.local.dao.QuizDao
import com.studycompanion.data.local.dao.DocumentDao
import com.studycompanion.data.local.dao.AppNotificationDao
import com.studycompanion.data.local.entities.AppNotificationEntity
import com.studycompanion.data.local.entities.QuizAttemptEntity
import com.studycompanion.data.local.entities.QuizEntity
import com.studycompanion.data.local.entities.QuizQuestionEntity
import com.studycompanion.data.local.entities.CountdownEntity
import com.studycompanion.data.local.entities.FlashcardEntity
import com.studycompanion.data.local.entities.DocumentEntity


@Database(
    entities = [
        SubjectEntity::class,
        TopicEntity::class,
        ReminderEntity::class,
        StudySessionEntity::class,
        FocusSessionEntity::class,
        AssessmentEntity::class,
        BookEntity::class,
        ReadingLogEntity::class,
        NoteEntity::class,
        TagEntity::class,
        NoteTagCrossRef::class,
        FlashcardEntity::class,
        CountdownEntity::class,
        QuizEntity::class,
        QuizQuestionEntity::class,
        QuizAttemptEntity::class,
        AppNotificationEntity::class,
        DocumentEntity::class,
    ],
    version = 16,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class StudyDatabase : RoomDatabase() {
    abstract fun subjectDao(): SubjectDao
    abstract fun topicDao(): TopicDao
    abstract fun reminderDao(): ReminderDao
    abstract fun studySessionDao(): StudySessionDao
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun assessmentDao(): AssessmentDao
    abstract fun bookDao(): BookDao
    abstract fun readingLogDao(): ReadingLogDao
    abstract fun noteDao(): NoteDao
    abstract fun tagDao(): TagDao
    abstract fun flashcardDao(): FlashcardDao
    abstract fun countdownDao(): CountdownDao
    abstract fun quizDao(): QuizDao
    abstract fun appNotificationDao(): AppNotificationDao
    abstract fun documentDao(): DocumentDao
}