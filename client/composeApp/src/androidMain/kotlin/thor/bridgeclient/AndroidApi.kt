package thor.bridgeclient

import io.ktor.client.engine.okhttp.OkHttp

fun androidBridgeApi(): BridgeApi =
    BridgeApi(
        bridgeHttpClient(OkHttp) {
            config { retryOnConnectionFailure(false) }
        },
    )
