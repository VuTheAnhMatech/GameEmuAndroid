package com.vutheanh.gameemuandroid.domain.usecase

import com.vutheanh.gameemuandroid.domain.model.Cartridge
import com.vutheanh.gameemuandroid.domain.repository.CartridgeRepository

internal class OpenCartridgeUseCase(private val repository: CartridgeRepository) {
    suspend operator fun invoke(id: String) = repository.read(id)
    fun remember(cart: Cartridge) = repository.remember(cart)
}
