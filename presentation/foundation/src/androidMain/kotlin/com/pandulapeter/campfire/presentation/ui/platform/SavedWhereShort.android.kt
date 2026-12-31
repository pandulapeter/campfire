/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import android.os.Parcel
import android.os.Parcelable

internal actual fun heldWhereShort(value: Any): Any = SavedWhereShort(value)

internal actual fun valueHeldIn(saved: Any) = (saved as SavedWhereShort).value

/** Holds [value] in the process, however long it is, and is written without one that is too long. */
internal class SavedWhereShort(val value: Any?) : Parcelable {

    override fun describeContents() = 0

    override fun writeToParcel(parcel: Parcel, flags: Int) {
        val start = parcel.dataPosition()
        parcel.writeValue(value)
        if (parcel.dataPosition() - start <= MAX_SAVED_VALUE_LENGTH) return
        parcel.setDataSize(start)
        parcel.setDataPosition(start)
        parcel.writeValue(null)
    }

    companion object {

        @JvmField
        val CREATOR = object : Parcelable.ClassLoaderCreator<SavedWhereShort> {
            override fun createFromParcel(parcel: Parcel, loader: ClassLoader?) =
                SavedWhereShort(parcel.readValue(loader ?: SavedWhereShort::class.java.classLoader))

            override fun createFromParcel(parcel: Parcel) = createFromParcel(parcel, null)

            override fun newArray(size: Int) = arrayOfNulls<SavedWhereShort>(size)
        }
    }
}
