package com.nungil.walk

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.nungil.R
import com.nungil.contract.Lang
import com.nungil.core.walk.GoQuestion
import com.nungil.core.walk.GoState
import com.nungil.core.walk.Place
import com.nungil.core.walk.PlaceKind
import com.nungil.core.walk.PlaceNames
import com.nungil.core.walk.RoutePhrases
import com.nungil.core.walk.WalkPhrases
import com.nungil.databinding.WalkingFragmentBinding

/**
 * Go mode's part of the walk screen (owner I): "Where to?" with the search, the usual places, the saved ones and the
 * last destinations; what a search found; and while navigating the direction card (arrow, next instruction, distances,
 * arrival) with the walker's questions as buttons. Main thread only.
 */
class GoPanel(private val b: WalkingFragmentBinding, private val on: Listener) {

    interface Listener {
        fun search(query: String)
        fun mic()
        fun pick(place: Place)
        fun home()
        fun nearest(kind: PlaceKind)
        fun ask(question: GoQuestion)

        /** [name] null: ask for one. */
        fun save(name: String?)
        fun delete(place: Place)
    }

    private val context get() = b.root.context

    init {
        b.walkingGoQuery.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                query().takeIf { it.isNotEmpty() }?.let { on.search(it) }
                true
            } else {
                false
            }
        }
        b.walkingGoMic.setOnClickListener { on.mic() }
        with(b.walkingGoStart) {
            walkingGoHome.setOnClickListener { on.home() }
            walkingGoBus.setOnClickListener { on.nearest(PlaceKind.BUS) }
            walkingGoMetro.setOnClickListener { on.nearest(PlaceKind.METRO) }
            walkingGoPharmacy.setOnClickListener { on.nearest(PlaceKind.PHARMACY) }
            walkingGoClinic.setOnClickListener { on.nearest(PlaceKind.CLINIC) }
            walkingGoHospital.setOnClickListener { on.nearest(PlaceKind.HOSPITAL) }
            walkingGoWhereAmI.setOnClickListener { on.ask(GoQuestion.WHERE_AM_I) }
            walkingGoSave.setOnClickListener { on.save(null) }
            ViewCompat.setAccessibilityHeading(walkingGoSavedTitle, true)
            ViewCompat.setAccessibilityHeading(walkingGoRecentTitle, true)
        }
        with(b.walkingGoControls) {
            walkingAskFar.setOnClickListener { on.ask(GoQuestion.HOW_FAR) }
            walkingAskWay.setOnClickListener { on.ask(GoQuestion.WHICH_WAY) }
            walkingAskRepeat.setOnClickListener { on.ask(GoQuestion.REPEAT) }
            walkingAskRoute.setOnClickListener { on.ask(GoQuestion.OVERVIEW) }
            walkingAskWhere.setOnClickListener { on.ask(GoQuestion.WHERE_AM_I) }
        }
    }

    /** The search step; the start page under it unless [query] is already being looked for. */
    fun showSearch(query: String = "") {
        fill(true)
        b.walkingGoPanel.visibility = View.VISIBLE
        b.walkingGoSearch.visibility = View.VISIBLE
        b.walkingGoDirection.visibility = View.GONE
        b.walkingGoControls.root.visibility = View.GONE
        b.walkingGoResults.removeAllViews()
        b.walkingGoQuery.setText(query)
        showStart(query.isBlank())
    }

    private fun showStart(start: Boolean) {
        b.walkingGoStart.root.visibility = if (start) View.VISIBLE else View.GONE
        b.walkingGoResults.visibility = if (start) View.GONE else View.VISIBLE
    }

    /** The saved places and the last destinations, with their distance when it is known where the walker is. */
    fun showPlaces(saved: List<Pair<Place, Double?>>, recent: List<Pair<Place, Double?>>, lang: Lang) {
        with(b.walkingGoStart) {
            walkingGoSavedList.removeAllViews()
            if (saved.none { PlaceNames.isHome(it.first.name) }) {
                addButton(walkingGoSavedList, context.getString(R.string.walking_go_save_home)) { on.save(HOME.getValue(lang)) }
            }
            for ((place, metres) in saved) addPlace(walkingGoSavedList, place, metres, lang, deletable = true)
            walkingGoRecentList.removeAllViews()
            for ((place, metres) in recent) addPlace(walkingGoRecentList, place, metres, lang, deletable = true)
            walkingGoRecentTitle.visibility = if (recent.isEmpty()) View.GONE else View.VISIBLE
        }
    }

    fun showSearching() {
        showStart(false)
        b.walkingGoResults.removeAllViews()
        b.walkingGoResults.addView(label(context.getString(R.string.walking_go_searching)))
    }

    /** Candidates with their distance; tapping one starts the route. */
    fun showResults(places: List<Pair<Place, Double>>, lang: Lang) {
        showStart(false)
        b.walkingGoResults.removeAllViews()
        if (places.isEmpty()) b.walkingGoResults.addView(label(context.getString(R.string.walking_go_none)))
        for ((place, metres) in places) addPlace(b.walkingGoResults, place, metres, lang, deletable = false)
    }

    private fun addPlace(list: LinearLayout, place: Place, metres: Double?, lang: Lang, deletable: Boolean) {
        val text = place.name + (metres?.let { " · " + WalkPhrases.far(it, lang) } ?: "")
        val button = addButton(list, text) { on.pick(place) }
        if (!deletable) return
        button.setOnLongClickListener {
            askToDelete(place)
            true
        }
        ViewCompat.replaceAccessibilityAction(button, AccessibilityActionCompat.ACTION_LONG_CLICK, context.getString(R.string.walking_go_delete), null)
    }

    private fun addButton(list: LinearLayout, text: String, onClick: () -> Unit): MaterialButton {
        val button = LayoutInflater.from(context).inflate(R.layout.walking_go_result, list, false) as MaterialButton
        button.text = text
        button.setOnClickListener { onClick() }
        list.addView(button)
        return button
    }

    private fun askToDelete(place: Place) {
        MaterialAlertDialogBuilder(context)
            .setTitle(context.getString(R.string.walking_go_delete_ask, place.name))
            .setPositiveButton(R.string.walking_go_delete) { _, _ -> on.delete(place) }
            .setNegativeButton(R.string.walking_go_cancel, null)
            .show()
    }

    /** [arrowDeg] null when there is no compass: the arrow then stays hidden. [arrival]: the time left and the clock. */
    fun showDirection(state: GoState, arrowDeg: Float?, arrival: String, lang: Lang) {
        fill(false)
        b.walkingGoPanel.visibility = View.VISIBLE
        b.walkingGoSearch.visibility = View.GONE
        b.walkingGoResults.visibility = View.GONE
        b.walkingGoStart.root.visibility = View.GONE
        b.walkingGoDirection.visibility = View.VISIBLE
        b.walkingGoControls.root.visibility = View.VISIBLE
        b.walkingGoInstruction.show(state.instruction)
        b.walkingGoDistance.show(RoutePhrases.goDistance(state.toTargetM, state.remainingM, lang))
        b.walkingGoArrival.show(arrival)
        b.walkingGoArrow.visibility = if (arrowDeg == null) View.INVISIBLE else View.VISIBLE
        if (arrowDeg != null) b.walkingGoArrow.rotation = arrowDeg
    }

    /** The minute update's button says whether it is on, and turns it the other way. */
    fun showUpdates(quiet: Boolean) {
        with(b.walkingGoControls.walkingAskUpdates) {
            setText(if (quiet) R.string.walking_updates_off else R.string.walking_updates_on)
            setOnClickListener { on.ask(if (quiet) GoQuestion.UPDATES_ON else GoQuestion.QUIET) }
        }
    }

    /** The typed place, for the Go button. */
    fun query(): String = b.walkingGoQuery.text?.toString()?.trim().orEmpty()

    /** Search step: the panel takes the camera's space. Navigation: it shares it with the camera. */
    private fun fill(search: Boolean) {
        val weight = if (search) 1f else ROUTE_WEIGHT
        val lp = b.walkingGoPanel.layoutParams as LinearLayout.LayoutParams
        if (lp.height == 0 && lp.weight == weight) return
        lp.height = 0
        lp.weight = weight
        b.walkingGoPanel.layoutParams = lp
    }

    /** Five times a second: the same text again would lay the screen out again for nothing. */
    private fun TextView.show(new: String) {
        if (text.toString() != new) text = new
    }

    private fun label(text: String) = TextView(context).apply {
        layoutParams = ViewGroup.MarginLayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        setTextAppearance(R.style.TextAppearance_Nungil_Body)
        this.text = text
    }

    private companion object {
        /** To the camera's 1: the card and three rows of buttons. */
        const val ROUTE_WEIGHT = 5f

        /** What home is saved as; PlaceNames.isHome knows it in every language. */
        val HOME = mapOf(Lang.EN to "home", Lang.KO to "집", Lang.UZ to "uy")
    }
}
