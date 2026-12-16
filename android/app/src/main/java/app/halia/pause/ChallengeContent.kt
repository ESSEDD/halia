package app.halia.pause

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.halia.R
import app.halia.design.BigWord
import app.halia.design.FilledPill
import app.halia.design.Halia
import app.halia.design.HaliaField
import app.halia.design.HaliaType
import app.halia.design.Label
import app.halia.design.OutlinedPill
import app.halia.design.Say
import app.halia.domain.pause.Challenge
import app.halia.domain.pause.Challenge.Answer
import app.halia.domain.pause.TimeOfDay

/**
 * Something to do before going in that asks for attention. There is no hurry and no penalty.
 *
 * With the keyboard open there is only room for what matters: the question gets smaller and the
 * buttons stay where they are, over it.
 *
 * @param typed what is already in the field, for images.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChallengeContent(
    state: PauseState,
    time: TimeOfDay,
    actions: PauseActions,
    onWhy: () -> Unit,
    isTyping: Boolean = WindowInsets.isImeVisible,
    typed: String = ""
) {
    val enter = { actions.onGoIn(state.challengeMinutes) }
    when (Challenge.of(state.opensToday)) {
        Challenge.WORD -> WordChallenge(state, time, actions, onWhy, isTyping, typed, enter)
        Challenge.PURPOSE -> PurposeChallenge(state, time, actions, onWhy, isTyping, typed, enter)
    }
}

@Composable
private fun WordChallenge(
    state: PauseState,
    time: TimeOfDay,
    actions: PauseActions,
    onWhy: () -> Unit,
    isTyping: Boolean,
    typed: String,
    onRight: () -> Unit
) {
    val words = stringArrayResource(R.array.challenge_words)
    var misses by rememberSaveable { mutableIntStateOf(0) }
    var attempt by rememberSaveable { mutableStateOf(typed) }
    var message by rememberSaveable { mutableStateOf<Int?>(null) }
    val word = words[(state.wordSeed + misses / Challenge.MISSES_PER_WORD) % words.size]
    fun check() {
        if (attempt.isBlank()) return
        val answer = Challenge.check(word, attempt)
        if (answer == Answer.RIGHT) return onRight()
        misses++
        val isAnother = misses % Challenge.MISSES_PER_WORD == 0
        if (isAnother) attempt = ""
        message = when {
            isAnother -> R.string.challenge_another
            answer == Answer.ALMOST -> R.string.challenge_almost
            else -> R.string.challenge_wrong
        }
    }
    ChallengeLayout(state, time, actions, onWhy, isTyping, ::check) {
        BigWord(word, Modifier.padding(horizontal = 4.dp, vertical = Halia.small))
        HaliaField(
            stringResource(R.string.challenge_word_field),
            attempt,
            { attempt = it },
            isLabelShown = !isTyping,
            style = HaliaType.title.copy(textAlign = TextAlign.Center),
            keyboard = keyboard(KeyboardCapitalization.Characters),
            onSubmit = ::check
        )
        Below(message?.let { stringResource(it) }, isNews = true)
        if (message == null) Below(goingIn(state))
    }
}

@Composable
private fun PurposeChallenge(
    state: PauseState,
    time: TimeOfDay,
    actions: PauseActions,
    onWhy: () -> Unit,
    isTyping: Boolean,
    typed: String,
    onRight: () -> Unit
) {
    // It is for the user to think: Halia does not keep it
    var purpose by rememberSaveable { mutableStateOf(typed) }
    var isMissing by rememberSaveable { mutableStateOf(false) }
    val words = Challenge.countWords(purpose)
    fun check() {
        if (words >= Challenge.PURPOSE_WORDS) onRight() else isMissing = true
    }
    ChallengeLayout(state, time, actions, onWhy, isTyping, ::check) {
        HaliaField(
            stringResource(R.string.challenge_purpose_field),
            purpose,
            { purpose = it },
            Modifier.padding(top = Halia.block),
            isLabelShown = !isTyping,
            keyboard = keyboard(KeyboardCapitalization.Sentences),
            onSubmit = ::check
        )
        val helper = if (isMissing && words < Challenge.PURPOSE_WORDS) {
            R.string.challenge_purpose_missing
        } else {
            R.string.challenge_purpose_helper
        }
        Below(
            stringResource(helper),
            stringResource(
                R.string.challenge_purpose_count,
                words.coerceAtMost(Challenge.PURPOSE_WORDS),
                Challenge.PURPOSE_WORDS
            )
        )
        Below(goingIn(state))
    }
}

@Composable
private fun ChallengeLayout(
    state: PauseState,
    time: TimeOfDay,
    actions: PauseActions,
    onWhy: () -> Unit,
    isTyping: Boolean,
    onCheck: () -> Unit,
    content: @Composable () -> Unit
) {
    val res = LocalContext.current.resources
    PauseLayout(state, onWhy, buttons = {
        OutlinedPill(stringResource(R.string.challenge_check), onCheck)
        FilledPill(
            stringResource(if (state.isNight) R.string.go_to_sleep else R.string.stay_out),
            actions.onLeave
        )
    }) {
        if (isTyping) {
            Label(res.title(state), Modifier.padding(horizontal = 4.dp))
        } else {
            Say(res.context(state, time), res.title(state))
        }
        content()
    }
}

/** A line under the field, and how it goes at its other end. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Below(text: String?, count: String? = null, isNews: Boolean = false) {
    if (text == null) return
    FlowRow(
        Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = Halia.small),
        Arrangement.SpaceBetween
    ) {
        val polite = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
        if (isNews) Text(text, polite) else Label(text)
        if (count != null) Text(count, polite, style = HaliaType.label)
    }
}

/** For how long, which the challenge does not ask. */
@Composable
private fun goingIn(state: PauseState): String? =
    state.challengeMinutes?.let { stringResource(R.string.challenge_minutes, it) }

private fun keyboard(capitals: KeyboardCapitalization) = KeyboardOptions(
    capitalization = capitals,
    autoCorrectEnabled = false,
    imeAction = ImeAction.Go
)
