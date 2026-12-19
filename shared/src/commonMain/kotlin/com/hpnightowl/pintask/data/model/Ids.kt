package com.hpnightowl.pintask.data.model

import kotlin.uuid.Uuid

/** A new random id for a list or task, in the same UUID text form earlier versions stored. */
fun newId(): String = Uuid.random().toString()
