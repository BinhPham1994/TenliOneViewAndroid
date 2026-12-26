package com.tenli.oneview.data.local

import android.content.SharedPreferences
import com.google.gson.Gson
import com.tenli.oneview.data.network.retrofit.LoginAuthClient

object GlobalData {
    @Volatile
    lateinit var preferences: SharedPreferences

    /**
     * Gson gọn nhẹ chỉ dành cho khôi phục phiên đăng nhập & cấu hình module lúc mở app,
     * tránh nạp sớm [LoginAuthClient] cùng 12 TypeAdapter mạng trên Main Thread trước Frame 1.
     */
    val sessionGson: Gson by lazy { Gson() }

    /** Gson đầy đủ (lười biếng) cho các API/cache mạng, chỉ khởi tạo khi thực sự dùng ở luồng nền. */
    val gson: Gson
        get() = LoginAuthClient.gson
}