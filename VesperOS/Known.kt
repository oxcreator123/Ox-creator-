package os.vesper.launcher
/** Package names used only to redact notification text and badge apps. Apps are launched through the same code path as every other app. */
object Known {
    val payment = setOf("com.google.android.apps.nbu.paisa.user","com.phonepe.app","net.one97.paytm","in.org.npci.upiapp",
        "com.sbi.lotusintouch","com.snapwork.hdfc","com.csam.icici.bank.imobile","com.axis.mobile","com.amazon.mShop.android.shopping")
    val stores = setOf("com.android.vending","com.sec.android.app.samsungapps","com.amazon.venezia","com.huawei.appmarket","com.xiaomi.mipicks","com.heytap.market","com.vivo.appstore")
}
