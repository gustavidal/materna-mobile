package com.techbridge.materna.models.requests

data class LoginRequest(
    val email: String,
    val senha: String
)