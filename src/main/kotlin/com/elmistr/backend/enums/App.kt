package com.elmistr.backend.enums

/** The apps that people sign in to. One phone number can have an account in each. */
enum class App(val roleName: RoleName) { TEACHER(RoleName.TEACHER), USER(RoleName.USER) }
