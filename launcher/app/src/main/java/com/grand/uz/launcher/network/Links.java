package com.grand.uz.launcher.network;

import com.google.gson.annotations.SerializedName;
import java.util.List;
import okhttp3.HttpUrl;

/** Wire format of granduzapi.json. Version codes are positive, increasing integers. */
public final class Links {
    @SerializedName("project") public String project;
    @SerializedName("clientVersionCode") public int clientVersion;
    @SerializedName("gameFilesVersionCode") public int cacheVersion;
    @SerializedName("URL_CLIENT") public String clientUrl;
    @SerializedName("URL_GAME_FILES") public String cacheUrl;
    @SerializedName("clientSha256") public String clientHash;
    @SerializedName("gameFilesSha256") public String cacheHash;
    @SerializedName("updateSha256") public String patchHash;
    @SerializedName("URL_GAME_FILES_UPD") public String patchUrl;
    @SerializedName("updateFromVersionCode") public int patchBase;
    @SerializedName("updateFromVersions") public int[] patchBases;
    @SerializedName("URL_INSTAGRAM") public String instagram;
    @SerializedName("URL_TELEGRAM") public String telegram;
    @SerializedName("URL_VK") public String vk;
    @SerializedName("URL_DISCORD") public String discord;
    @SerializedName("URL_YOUTUBE") public String youtube;
    @SerializedName("URL_FORUM") public String forum;
    @SerializedName("URL_DONATE") public String donate;
    @SerializedName("servers") public List<Server> servers;
    @SerializedName("news") public List<Story> news;

    public static boolean isHttps(String url) {
        if (url == null || url.contains("/OWNER/REPO/")) return false;
        HttpUrl parsed = HttpUrl.parse(url);
        return parsed != null && parsed.isHttps() && parsed.username().isEmpty()
                && parsed.password().isEmpty();
    }

    public boolean hasClientUpdate(int installed) {
        return clientVersion > installed;
    }

    public boolean hasCacheUpdate(int installed) {
        return cacheVersion > installed;
    }

    @SerializedName("fullCacheVersionCode") public int fullVersion;
    @SerializedName("previousPatchBase") public int previousBase;
    @SerializedName("previousPatchUrl") public String previousUrl;
    @SerializedName("previousPatchSha256") public String previousHash;

    @SerializedName("bridgeVersion") public int bridgeVersion;
    @SerializedName("bridgeFrom") public int[] bridgeFrom;
    @SerializedName("bridgeUrl") public String bridgeUrl;
    @SerializedName("bridgeSha256") public String bridgeHash;

    public boolean needsBridge(int installed) {
        if (installed<=0 || installed>=bridgeVersion || !directPatch(bridgeVersion)
                || bridgeFrom==null || !isHttps(bridgeUrl) || bridgeHash==null
                || !bridgeHash.matches("[0-9a-fA-F]{64}")) return false;
        for (int v : bridgeFrom) if (installed==v) return true;
        return false;
    }

    public boolean needsPreviousPatch(int installed) {
        return installed > 0 && installed == previousBase && installed < fullVersion
                && fullVersion < cacheVersion && (directPatch(fullVersion) || needsBridge(fullVersion))
                && isHttps(previousUrl) && previousHash != null && previousHash.matches("[0-9a-fA-F]{64}");
    }

    public boolean canPatch(int installed) {
        return directPatch(installed) || needsBridge(installed) || needsPreviousPatch(installed);
    }

    private boolean directPatch(int installed) {
        if (installed <= 0 || !hasCacheUpdate(installed) || !isHttps(patchUrl)) return false;
        if (patchBase == installed) return true;
        if (patchBases != null) for (int version : patchBases) if (installed == version) return true;
        return false;
    }
}
