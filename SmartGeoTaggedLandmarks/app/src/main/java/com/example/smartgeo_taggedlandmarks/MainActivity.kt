//package com.example.smartgeo_taggedlandmarks
//
//import android.os.Bundle
//import androidx.activity.enableEdgeToEdge
//import androidx.appcompat.app.AppCompatActivity
//import androidx.core.view.ViewCompat
//import androidx.core.view.WindowInsetsCompat
//import androidx.fragment.app.Fragment
//import androidx.lifecycle.Lifecycle
//import com.google.android.material.bottomnavigation.BottomNavigationView
//import com.example.smartgeo_taggedlandmarks.ui.MapFragment
//import com.example.smartgeo_taggedlandmarks.ui.LandmarksFragment
//import com.example.smartgeo_taggedlandmarks.ui.ActivityFragment
//import com.example.smartgeo_taggedlandmarks.ui.AddViewFragment
//
//class MainActivity : AppCompatActivity() {
//
//    private var selectedTabId = R.id.nav_map
//
//    override fun onCreate(savedInstanceState: Bundle?) {
//
//        super.onCreate(savedInstanceState)
//
//        enableEdgeToEdge()
//
//        setContentView(R.layout.activity_main)
//
//        // Handle system bars
//        ViewCompat.setOnApplyWindowInsetsListener(
//            findViewById(R.id.main)
//        ) { v, insets ->
//
//            val systemBars = insets.getInsets(
//                WindowInsetsCompat.Type.systemBars()
//            )
//
//            v.setPadding(
//                systemBars.left,
//                systemBars.top,
//                systemBars.right,
//                systemBars.bottom
//            )
//
//            insets
//        }
//
//        // Initialize bottom navigation
//        val bottomNavigation =
//            findViewById<BottomNavigationView>(
//                R.id.bottom_navigation
//            )
//
//        // Restore previously selected tab
//        selectedTabId = savedInstanceState?.getInt(
//            "selected_tab_id",
//            R.id.nav_map
//        ) ?: R.id.nav_map
//
//        // Display initial or previously selected screen
//        showFragment(selectedTabId)
//
//        bottomNavigation.selectedItemId = selectedTabId
//
//        // Handle bottom navigation clicks
//        bottomNavigation.setOnItemSelectedListener { item ->
//
//            showFragment(item.itemId)
//        }
//    }
//
//    // Display selected fragment without destroying other fragments
//    private fun showFragment(itemId: Int): Boolean {
//
//        val fragmentManager = supportFragmentManager
//
//        if (fragmentManager.isStateSaved) {
//            return false
//        }
//
//        // Assign a unique tag to each fragment
//        val fragmentTag = when (itemId) {
//
//            R.id.nav_map -> "MAP_FRAGMENT"
//
//            R.id.nav_landmarks -> "LANDMARKS_FRAGMENT"
//
//            R.id.nav_activity -> "ACTIVITY_FRAGMENT"
//
//            R.id.nav_add_view -> "ADD_VIEW_FRAGMENT"
//
//            else -> return false
//        }
//
//        // Check whether the fragment already exists
//        val existingFragment =
//            fragmentManager.findFragmentByTag(fragmentTag)
//
//        // Create a fragment only when opened for the first time
//        val targetFragment: Fragment =
//            existingFragment ?: when (itemId) {
//
//                R.id.nav_map -> MapFragment()
//
//                R.id.nav_landmarks -> LandmarksFragment()
//
//                R.id.nav_activity -> ActivityFragment()
//
//                R.id.nav_add_view -> AddViewFragment()
//
//                else -> return false
//            }
//
//        val transaction =
//            fragmentManager.beginTransaction()
//
//        transaction.setReorderingAllowed(true)
//
//        // Hide other fragments without destroying their views
//        fragmentManager.fragments.forEach { fragment ->
//
//            if (fragment.id == R.id.fragment_container &&
//                fragment != targetFragment
//            ) {
//
//                transaction.hide(fragment)
//
//                transaction.setMaxLifecycle(
//                    fragment,
//                    Lifecycle.State.STARTED
//                )
//            }
//        }
//
//        // Add new fragment or display existing fragment
//        if (existingFragment == null) {
//
//            transaction.add(
//                R.id.fragment_container,
//                targetFragment,
//                fragmentTag
//            )
//
//        } else {
//
//            transaction.show(targetFragment)
//        }
//
//        // Resume the currently selected fragment
//        transaction.setMaxLifecycle(
//            targetFragment,
//            Lifecycle.State.RESUMED
//        )
//
//        transaction.setPrimaryNavigationFragment(
//            targetFragment
//        )
//
//        transaction.commitNow()
//
//        selectedTabId = itemId
//
//        return true
//    }
//
//    // Save selected tab during activity recreation
//    override fun onSaveInstanceState(outState: Bundle) {
//
//        outState.putInt(
//            "selected_tab_id",
//            selectedTabId
//        )
//
//        super.onSaveInstanceState(outState)
//    }
//}

package com.example.smartgeo_taggedlandmarks

import android.os.Bundle
import android.util.Log
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.example.smartgeo_taggedlandmarks.ui.MapFragment
import com.example.smartgeo_taggedlandmarks.ui.LandmarksFragment
import com.example.smartgeo_taggedlandmarks.ui.ActivityFragment
import com.example.smartgeo_taggedlandmarks.ui.AddViewFragment
import com.example.smartgeo_taggedlandmarks.repository.VisitRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private var selectedTabId = R.id.nav_map

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        setContentView(R.layout.activity_main)

        // Handle system bars
        ViewCompat.setOnApplyWindowInsetsListener(
            findViewById(R.id.main)
        ) { v, insets ->

            val systemBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
            )

            v.setPadding(
                systemBars.left,
                systemBars.top,
                systemBars.right,
                systemBars.bottom
            )

            insets
        }

        // Initialize bottom navigation
        val bottomNavigation =
            findViewById<BottomNavigationView>(
                R.id.bottom_navigation
            )

        // Restore previously selected tab
        selectedTabId = savedInstanceState?.getInt(
            "selected_tab_id",
            R.id.nav_map
        ) ?: R.id.nav_map

        // Display initial or previously selected screen
        showFragment(selectedTabId)

        bottomNavigation.selectedItemId = selectedTabId

        // Handle bottom navigation clicks
        bottomNavigation.setOnItemSelectedListener { item ->

            showFragment(item.itemId)
        }

        // Recover unfinished visits on application startup
        recoverPendingVisits()
    }

    // =====================================
    // RECOVER UNFINISHED VISITS
    // =====================================

    private fun recoverPendingVisits() {

        lifecycleScope.launch {

            try {

                val repository =
                    VisitRepository(applicationContext)

                // Retrieve and reschedule unfinished visits
                repository.resumePendingVisits()

                Log.d(
                    "VisitRecovery",
                    "Pending visit recovery checked."
                )

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                Log.e(
                    "VisitRecovery",
                    "Failed to recover pending visits.",
                    e
                )
            }
        }
    }

    // =====================================
    // DISPLAY SELECTED FRAGMENT
    // =====================================

    private fun showFragment(itemId: Int): Boolean {

        val fragmentManager = supportFragmentManager

        if (fragmentManager.isStateSaved) {
            return false
        }

        // Assign a unique tag to each fragment
        val fragmentTag = when (itemId) {

            R.id.nav_map -> "MAP_FRAGMENT"

            R.id.nav_landmarks -> "LANDMARKS_FRAGMENT"

            R.id.nav_activity -> "ACTIVITY_FRAGMENT"

            R.id.nav_add_view -> "ADD_VIEW_FRAGMENT"

            else -> return false
        }

        // Check whether the fragment already exists
        val existingFragment =
            fragmentManager.findFragmentByTag(fragmentTag)

        // Create a fragment only when opened for the first time
        val targetFragment: Fragment =
            existingFragment ?: when (itemId) {

                R.id.nav_map -> MapFragment()

                R.id.nav_landmarks -> LandmarksFragment()

                R.id.nav_activity -> ActivityFragment()

                R.id.nav_add_view -> AddViewFragment()

                else -> return false
            }

        val transaction =
            fragmentManager.beginTransaction()

        transaction.setReorderingAllowed(true)

        // Hide other fragments without destroying their views
        fragmentManager.fragments.forEach { fragment ->

            if (
                fragment.id == R.id.fragment_container &&
                fragment != targetFragment
            ) {

                transaction.hide(fragment)

                transaction.setMaxLifecycle(
                    fragment,
                    Lifecycle.State.STARTED
                )
            }
        }

        // Add new fragment or display existing fragment
        if (existingFragment == null) {

            transaction.add(
                R.id.fragment_container,
                targetFragment,
                fragmentTag
            )

        } else {

            transaction.show(targetFragment)
        }

        // Resume the currently selected fragment
        transaction.setMaxLifecycle(
            targetFragment,
            Lifecycle.State.RESUMED
        )

        transaction.setPrimaryNavigationFragment(
            targetFragment
        )

        transaction.commitNow()

        selectedTabId = itemId

        return true
    }

    // =====================================
    // SAVE SELECTED TAB
    // =====================================

    override fun onSaveInstanceState(outState: Bundle) {

        outState.putInt(
            "selected_tab_id",
            selectedTabId
        )

        super.onSaveInstanceState(outState)
    }
}