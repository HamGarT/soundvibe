package com.hamgar.soundvibe.core.di

import org.koin.core.module.Module

/** Provides MediaFileScanner and AudioPlayer with whatever their platform constructor needs. */
expect val platformModule: Module
