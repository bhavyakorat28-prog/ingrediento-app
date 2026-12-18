package com.bhavyakorat.ingrediento

/*
 * IngredientoApp: the "Application" class. Android creates it ONCE, before any screen,
 * when the app process starts (it's registered in AndroidManifest.xml as android:name).
 *
 * Its only job: build the AppContainer, the box that holds the app's shared objects
 * (database, repository…). Screens get them from here.
 */

import android.app.Application
import com.bhavyakorat.ingrediento.di.AppContainer

class IngredientoApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.startSeeding()   // load recipes.json into the database (background, first launch / new version)
    }
}
