package com.example.rentmanagement.ui.property

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.rentmanagement.data.local.entity.PropertyEntity
import com.example.rentmanagement.data.repository.PropertyRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PropertyListViewModel(
    private val repository: PropertyRepository,
) : ViewModel() {
    val properties: StateFlow<List<PropertyEntity>> = repository.observeAll().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    fun addProperty(property: PropertyEntity) {
        viewModelScope.launch {
            repository.add(property)
        }
    }

    class Factory(
        private val repository: PropertyRepository,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (!modelClass.isAssignableFrom(PropertyListViewModel::class.java)) {
                throw IllegalArgumentException("Unsupported ViewModel: ${modelClass.name}")
            }
            return modelClass.cast(PropertyListViewModel(repository))
        }
    }
}
