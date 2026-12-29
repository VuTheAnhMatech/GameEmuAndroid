import org.gradle.api.Plugin
import org.gradle.api.initialization.Settings
import org.gradle.api.logging.Logging
import org.gradle.kotlin.dsl.create
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption

/** Giống pod :git/:tag: `mtSdks { sdk(url, tag) }` clone đúng tag vào .sdks/<repo>-<tag> rồi includeBuild. */
class MtSdksPlugin : Plugin<Settings> {
    override fun apply(settings: Settings) {
        settings.extensions.create<MtSdks>("mtSdks", settings)
    }
}

/**
 * Xoá không đi theo symlink: SDK có link trỏ ra ngoài thì chỉ xoá link, không xoá file ở đích.
 * Bỏ read-only trước (Git for Windows đặt file pack read-only); không chmod qua link để khỏi đụng file ở đích.
 */
private fun File.rm() {
    val root = toPath()
    if (!Files.exists(root, LinkOption.NOFOLLOW_LINKS)) return
    runCatching {
        Files.walk(root).use { paths ->
            paths.sorted(Comparator.reverseOrder()).forEach { path ->
                val file = path.toFile()
                if (!Files.isSymbolicLink(path)) file.setWritable(true)
                file.delete()
            }
        }
    }
}

/** File đánh dấu clone do plugin tạo; nội dung là commit lúc clone. */
private val File.marker get() = resolve(".git/mt-sdks")

abstract class MtSdks(private val settings: Settings) {
    private val declared = mutableSetOf<File>()
    private val logger = Logging.getLogger(MtSdks::class.java)

    private fun git(vararg args: String, ssh: String? = null) = settings.providers.exec {
        commandLine("git", *args)
        environment("GIT_TERMINAL_PROMPT", "0")
        if (ssh != null) environment("GIT_SSH_COMMAND", ssh)
        isIgnoreExitValue = true
    }.also {
        try {
            it.result.get()
        } catch (error: Exception) {
            throw IllegalStateException("Không chạy được git. Cài git và thêm vào PATH rồi sync lại.", error)
        }
    }

    private fun output(vararg args: String, ssh: String? = null) = git(*args, ssh = ssh).run {
        standardOutput.asText.get().trim().takeIf { result.get().exitValue == 0 }
    }

    /**
     * Clone còn đúng commit lúc clone và không sửa file đã track (bỏ qua 2 file plugin tự ghi): xoá/thay được.
     * shortcut: file mới chưa track (build/, .gradle/ hay file dev tạo) không tính, nên file mới của dev vẫn có thể mất.
     */
    private fun File.untouched(): Boolean {
        val base = marker.takeIf { it.isFile }?.readText()?.trim() ?: return false
        return output("-C", path, "rev-parse", "HEAD") == base && output(
            "-C", path, "status", "--porcelain", "--untracked-files=no", "--ignore-submodules=dirty",
            "--", ".", ":(exclude)gradle.properties", ":(exclude)local.properties",
        ) == ""
    }

    init {
        // Xoá bản clone không còn khai báo (tag cũ) và thư mục tạm sót lại quá 1 giờ (sync bị ngắt).
        // Chỉ đụng thư mục plugin tạo (có marker) và chưa bị sửa: code dev tự để trong .sdks không bị mất.
        settings.gradle.settingsEvaluated {
            val now = System.currentTimeMillis()
            val pid = ProcessHandle.current().pid()
            settingsDir.resolve(".sdks").listFiles()?.forEach {
                if (it.name.startsWith(".")) {
                    val leftover = it.name.endsWith(".tmp") || it.name.endsWith(".old")
                    if (leftover && now - it.lastModified() > 3_600_000) it.rm()
                } else if (it !in declared && it.marker.isFile) {
                    if (!it.untouched()) {
                        logger.warn("mt-sdks: giữ lại $it vì có sửa đổi hoặc commit chưa push. Xoá tay khi không cần nữa.")
                        return@forEach
                    }
                    // Đổi tên trước rồi mới xoá: xoá dở không để lại bản clone hỏng mang tên thật.
                    val old = it.resolveSibling(".${it.name}.$pid.old")
                    if (it.renameTo(old)) old.rm()
                }
            }
        }
    }

    /** [gradleProperties] được ghi vào gradle.properties của SDK, ví dụ để hai SDK dùng chung một build con. */
    fun sdk(url: String, tag: String, vararg gradleProperties: Pair<String, Any>) = with(settings) {
        // Cả URL dạng git@host:Repo.git (không có /).
        val name = url.substringAfterLast('/').substringAfterLast(':').removeSuffix(".git")
        // Tag dạng release/2.0 không được tạo thư mục lồng.
        val dirName = "$name-" + tag.replace('/', '_')
        val dir = settingsDir.resolve(".sdks/$dirName")
        declared += dir
        // Clone từ bản plugin cũ chưa có marker: nhận là của plugin, lấy HEAD hiện tại làm mốc.
        if (dir.resolve(".git").isDirectory && !dir.marker.isFile) {
            output("-C", dir.path, "rev-parse", "HEAD")?.let(dir.marker::writeText)
        }
        // Tag bị dời trên remote thì clone lại. --offline, mạng lỗi hoặc remote không có tag: giữ bản đã clone.
        // Giữ cấu hình ssh của dev, chỉ thêm BatchMode/timeout để sync không treo chờ mật khẩu hay mạng chập chờn.
        fun batchSsh() = if (System.getenv("GIT_SSH") != null) null else
            (System.getenv("GIT_SSH_COMMAND") ?: output("config", "--get", "core.sshCommand") ?: "ssh") +
                " -o BatchMode=yes -o ConnectTimeout=5"
        // https: bỏ khi mạng gần như đứng quá 10 giây thay vì chờ timeout TCP.
        val http = if (url.startsWith("http")) arrayOf("-c", "http.lowSpeedLimit=1", "-c", "http.lowSpeedTime=10") else emptyArray()
        // Dòng cuối của ls-remote là commit thật (^{}) nếu là annotated tag.
        val remoteHead = if (!dir.isDirectory || startParameter.isOffline) null else
            git(*http, "ls-remote", url, "refs/tags/$tag", "refs/tags/$tag^{}", ssh = batchSsh()).run {
                if (result.get().exitValue == 0) {
                    standardOutput.asText.get().trim().lineSequence().lastOrNull()?.substringBefore('\t')?.takeIf { it.isNotEmpty() }
                } else {
                    logger.warn("mt-sdks: không kiểm tra được tag $tag của $url, dùng bản đã clone. " + standardError.asText.get().trim())
                    null
                }
            }
        val base = dir.marker.takeIf { it.isFile }?.readText()?.trim()
        val stale = remoteHead != null && remoteHead != base
        check(!stale || dir.untouched()) {
            "Tag $tag của $url đã dời sang commit khác nhưng $dir có sửa đổi hoặc commit chưa push. " +
                "Push hoặc bỏ sửa đổi (hoặc xoá thư mục) rồi sync lại."
        }
        if (!dir.isDirectory || stale) {
            // Clone vào thư mục tạm rồi đổi tên: sync bị ngắt giữa chừng không để lại bản clone dở.
            val pid = ProcessHandle.current().pid()
            val tmp = dir.resolveSibling(".$dirName.$pid.tmp")
            tmp.rm()
            val clone = git("clone", "--quiet", "--depth", "1", "--branch", tag, "--recurse-submodules", "--shallow-submodules", url, tmp.path)
            check(clone.result.get().exitValue == 0) {
                "Không clone được $url tag $tag:\n" + clone.standardError.asText.get().trim()
            }
            output("-C", tmp.path, "rev-parse", "HEAD")?.let(tmp.marker::writeText)
            if (stale && dir.marker.takeIf { it.isFile }?.readText()?.trim() == remoteHead) {
                tmp.rm() // Process khác đã cập nhật xong trong lúc clone: không thay bản nó đang dùng.
            } else {
                val old = dir.resolveSibling(".$dirName.$pid.old")
                check(!stale || dir.renameTo(old) || !dir.exists()) {
                    "Không cập nhật được $dir: thư mục đang bị khoá, đóng chương trình đang mở nó rồi sync lại."
                }
                if (!tmp.renameTo(dir)) {
                    tmp.rm() // Process khác (Android Studio/CLI) đã clone xong trước.
                    check(dir.isDirectory) { "Không đổi tên được $tmp thành $dir." }
                }
                old.rm()
            }
        }
        // AGP chỉ đọc local.properties ở gốc từng build, nên chép của app vào SDK và submodule lồng.
        // Bỏ qua symlink (cả ở độ sâu tối đa, nơi onEnter không được gọi) để không ghi ra ngoài clone.
        val appLocal = settingsDir.resolve("local.properties")
        if (appLocal.isFile) dir.walkTopDown().maxDepth(3).onEnter { !Files.isSymbolicLink(it.toPath()) }
            .filter { !Files.isSymbolicLink(it.toPath()) }
            .filter { it.resolve("settings.gradle.kts").isFile || it.resolve("settings.gradle").isFile }
            .map { it.resolve("local.properties") }
            .filter { !it.isFile || it.readText() != appLocal.readText() }
            .forEach { appLocal.copyTo(it, overwrite = true) }
        // Các dòng sau marker do plugin quản lý: bỏ cặp khỏi sdk() thì dòng đó cũng bị xoá.
        // Dòng gốc của SDK giữ nguyên; .properties lấy giá trị cuối nên dòng sau marker ghi đè được.
        val file = dir.resolve("gradle.properties")
        val marker = "# mt-sdks"
        val current = if (file.isFile) file.readLines() else emptyList()
        val kept = current.takeWhile { it != marker }
        // Dấu / để đường dẫn Windows không bị hiểu là ký tự escape trong file .properties.
        val added = gradleProperties.map { (key, value) -> "$key=" + value.toString().replace('\\', '/') }
        val lines = if (added.isEmpty()) kept else kept + marker + added
        if (lines != current) file.writeText(lines.joinToString("\n", postfix = "\n"))
        includeBuild(dir) { this.name = name }
    }
}
