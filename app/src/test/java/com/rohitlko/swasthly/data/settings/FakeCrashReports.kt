package com.rohitlko.swasthly.data.settings

class FakeCrashReports(override var isOn: Boolean = false) : CrashReports {
    override fun turn(on: Boolean) {
        isOn = on
    }
}
