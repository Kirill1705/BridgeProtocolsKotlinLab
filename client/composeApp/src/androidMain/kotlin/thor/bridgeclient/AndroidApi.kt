package thor.bridgeclient

import io.ktor.client.engine.okhttp.OkHttp

public fun androidBridgeApi(): BridgeApi =
    BridgeApi(
        bridgeHttpClient(OkHttp) {
            config { retryOnConnectionFailure(false) }
        },
    )
