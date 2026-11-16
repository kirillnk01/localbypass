package com.localbypass.app.state

/** Состояние сервиса. STOPPING нужен, чтобы не запускать сервис, который ещё завершается. */
enum class Status { OFF, STARTING, ON, STOPPING, ERROR }
