package io.appfactory.veilcam.platform

/**
 * Strict Wave-3 tenant boundary identifier for VeilCam inside the shared Firebase project.
 * Never share collections, configs, or local storage with sibling Wave-3 tenants.
 */
object TenantConfig {
    const val APP_TENANT_ID: String = "veil-cam"
    const val SCHEMA_VERSION: Int = 1
}
