package org.hataplus.project.domain

import kotlinx.serialization.Serializable
//Зміна для ЛР
@Serializable
data class TelemetryData(
    val type: String,
    val value: Double,
    val time: String


    
)