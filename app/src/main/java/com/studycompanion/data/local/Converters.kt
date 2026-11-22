package com.studycompanion.data.local

import androidx.room.TypeConverter
import com.studycompanion.domain.models.ReminderStatus
import com.studycompanion.domain.models.RepeatRule
import com.studycompanion.domain.models.TopicStatus
import com.studycompanion.domain.models.SessionStatus
import com.studycompanion.domain.models.FocusStatus
import com.studycompanion.domain.models.AssessmentStatus
import com.studycompanion.domain.models.AssessmentType
import com.studycompanion.domain.models.BookStatus

class Converters {
    @TypeConverter fun fromTopicStatus(status: TopicStatus): Int = status.code
    @TypeConverter fun toTopicStatus(code: Int): TopicStatus = TopicStatus.fromCode(code)

    @TypeConverter fun fromRepeatRule(rule: RepeatRule): Int = rule.code
    @TypeConverter fun toRepeatRule(code: Int): RepeatRule = RepeatRule.fromCode(code)

    @TypeConverter fun fromReminderStatus(status: ReminderStatus): Int = status.code
    @TypeConverter fun toReminderStatus(code: Int): ReminderStatus = ReminderStatus.fromCode(code)
    @TypeConverter fun fromSessionStatus(status: SessionStatus): Int = status.code
    @TypeConverter fun toSessionStatus(code: Int): SessionStatus = SessionStatus.fromCode(code)
    @TypeConverter fun fromFocusStatus(status: FocusStatus): Int = status.code
    @TypeConverter fun toFocusStatus(code: Int): FocusStatus = FocusStatus.fromCode(code)
    @TypeConverter fun fromAssessmentType(type: AssessmentType): Int = type.code
    @TypeConverter fun toAssessmentType(code: Int): AssessmentType = AssessmentType.fromCode(code)

    @TypeConverter fun fromAssessmentStatus(status: AssessmentStatus): Int = status.code
    @TypeConverter fun toAssessmentStatus(code: Int): AssessmentStatus = AssessmentStatus.fromCode(code)

    @TypeConverter fun fromBookStatus(status: BookStatus): Int = status.code
    @TypeConverter fun toBookStatus(code: Int): BookStatus = BookStatus.fromCode(code)
}