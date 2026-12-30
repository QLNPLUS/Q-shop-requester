package com.qshop.requester;

/** Developer-only layout picker, independent of loader configuration on Fabric. */
public final class RequesterConfig {
    private RequesterConfig() {}
    public static boolean layoutDebugEnabled() { return Boolean.getBoolean("qshop.requester.layoutDebug"); }
}
