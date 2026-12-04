package com.panacea.rougeradar

private val outingCategories = setOf("Food", "Arts", "Film", "Comedy", "Music")
private val explicitDateIdea = Regex("""\b(date[ -]night|couples['’]?(?: night| class| workshop))\b""", RegexOption.IGNORE_CASE)
private val youthProgram = Regex("""\b(kids?|children|toddlers?|preschool|teens?|story[ -]?time)\b""", RegexOption.IGNORE_CASE)

// Feed entries often have only a title and category. Use those consistently for suggestions.
internal fun Event.isDateIdea(): Boolean =
    !youthProgram.containsMatchIn(title) &&
        (category in outingCategories || explicitDateIdea.containsMatchIn(title))
