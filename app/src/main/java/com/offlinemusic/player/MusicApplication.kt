package com.offlinemusic.player

import android.app.Application

/**
 * Application entry point. Coil's default singleton ImageLoader is used
 * by AsyncImage for album art (content://media/.../albumart/<id>),
 * so no custom ImageLoaderFactory is required.
 */
class MusicApplication : Application()
