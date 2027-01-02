package org.andstatus.todoagenda.testsupport

import android.os.Parcel
import android.widget.RemoteViews

internal fun parcelSize(views: RemoteViews): Int {
    val parcel = Parcel.obtain()
    try {
        views.writeToParcel(parcel, 0)
        return parcel.dataSize()
    } finally {
        parcel.recycle()
    }
}
