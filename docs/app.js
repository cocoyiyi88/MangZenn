(function () {
  const API_URL = "https://api.github.com/repos/cocoyiyi88/MangZenn/releases/latest";
  const FALLBACK_RELEASES = "https://github.com/cocoyiyi88/MangZenn/releases/latest";

  const downloadBtn = document.getElementById("download-btn");
  const downloadLabel = document.getElementById("download-label");
  const metaVersion = document.getElementById("meta-version");
  const metaSize = document.getElementById("meta-size");
  const metaDate = document.getElementById("meta-date");
  const releaseTitle = document.getElementById("release-title");
  const releaseLink = document.getElementById("release-link");
  const releaseNotes = document.getElementById("release-notes");

  function formatBytes(bytes) {
    if (!bytes || bytes <= 0) return "—";
    const mb = bytes / (1024 * 1024);
    return mb.toFixed(1) + " MB";
  }

  function formatDate(iso) {
    if (!iso) return "—";
    try {
      return new Date(iso).toLocaleDateString(undefined, {
        year: "numeric",
        month: "short",
        day: "numeric",
      });
    } catch (_) {
      return iso.slice(0, 10);
    }
  }

  async function loadLatestRelease() {
    try {
      const response = await fetch(API_URL, {
        headers: { Accept: "application/vnd.github+json" },
      });
      if (!response.ok) {
        throw new Error("HTTP " + response.status);
      }
      const data = await response.json();
      const assets = Array.isArray(data.assets) ? data.assets : [];
      const apkAsset = assets.find(
        (asset) =>
          typeof asset.name === "string" &&
          asset.name.toLowerCase().endsWith(".apk")
      );

      const tagName = data.tag_name || data.name || "v2.1.0";
      metaVersion.textContent = tagName;
      metaDate.textContent = formatDate(data.published_at || data.created_at);
      releaseTitle.textContent = data.name || "MangZenn " + tagName;
      releaseLink.href = data.html_url || FALLBACK_RELEASES;

      if (apkAsset) {
        downloadBtn.href = apkAsset.browser_download_url;
        downloadLabel.textContent = "Download APK (" + tagName + ")";
        metaSize.textContent = formatBytes(apkAsset.size);
      } else {
        downloadBtn.href = data.html_url || FALLBACK_RELEASES;
        metaSize.textContent = "Check Releases";
      }

      const body = (data.body || "").trim();
      releaseNotes.textContent = body || "Signed release build published via GitHub Actions.";
    } catch (_) {
      downloadBtn.href = FALLBACK_RELEASES;
      metaSize.textContent = "GitHub Releases";
      releaseNotes.textContent =
        "Visit the GitHub Releases page to download the latest signed MangZenn APK and view release notes.";
    }
  }

  loadLatestRelease();
})();
