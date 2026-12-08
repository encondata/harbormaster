package com.encondata.harbormaster

import android.app.Application
import com.encondata.harbormaster.auth.TokenStore
import com.encondata.harbormaster.data.Api

/** Holds the one TokenStore and Api for the process. */
class HarborApp : Application() {
    lateinit var store: TokenStore
        private set
    lateinit var api: Api
        private set

    override fun onCreate() {
        super.onCreate()
        store = TokenStore(this)
        api = Api(store)
    }
}
