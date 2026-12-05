package dev.binar.core.database.di

import javax.inject.Qualifier

@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class IoDispatcher

@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class DefaultDispatcher

/** Process-lifetime scope for work that must outlive a screen (e.g. clipboard clearing). */
@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class ApplicationScope
