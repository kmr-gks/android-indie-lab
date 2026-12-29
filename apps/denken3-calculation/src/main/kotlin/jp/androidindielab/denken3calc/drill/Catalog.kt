package jp.androidindielab.denken3calc.drill

internal object Catalog {
    val all = theory + power + machines + law
    val byId = all.associateBy(Template::id)
    val previousId = byId.keys.filter { it.endsWith("-2") }.associateWith { it.removeSuffix("-2") }
    fun available(includeDrafts: Boolean) = all.availableForBuild(includeDrafts)
}

internal fun List<Template>.availableForBuild(includeDrafts: Boolean) =
    filter { includeDrafts || it.reviewStatus == ReviewStatus.verified }

// Input lines are symbol|label|unit|values, steps are symbol|unit|expression,
// and each wrong answer line is expression|reason. The last step is the answer.
internal fun template(
    id: String, subject: Subject, field: String, title: String, scenario: String,
    given: String, answer: String, steps: String, errors: String,
    conversion: String = "",
    note: String, formula: String, substitution: String, extraSymbols: String = "", gap: Double = 0.05,
    range: ClosedFloatingPointRange<Double> = 0.0..Double.MAX_VALUE, integer: Boolean = false,
    reviewStatus: ReviewStatus = ReviewStatus.draft,
) = Template(
    id, subject, field, title, scenario,
    given.trimIndent().lines().map { row ->
        val (symbol, name, unit, values) = row.split('|')
        val linked = values.startsWith("=")
        val choices = values.removePrefix("=").split(' ')
        if (choices.first().toDoubleOrNull() == null) {
            InputRule(symbol, name, unit, choices.indices.map { (it + 1).toDouble() }, labels = choices)
        } else InputRule(symbol, name, unit, choices.map(String::toDouble), linked = linked)
    },
    answer,
    steps.trimIndent().lines().map { row ->
        val (symbol, unit, formula) = row.split('|')
        Step(symbol, unit, Expression(formula))
    },
    errors.trimIndent().lines().map { row ->
        val (formula, explanation) = row.split('|')
        WrongRule(Expression(formula), explanation)
    },
    conversion, note, formula, substitution, reviewStatus = reviewStatus, extraSymbols = extraSymbols, gap = gap, range = range, integer = integer,
)
