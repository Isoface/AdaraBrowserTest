package p2p.adara.adarabrowsertest.domain

import kotlinx.io.files.Path
import java.io.File

/**
 * @author AdrianSR / 22/2/2026 / 6:45 p. m.
 */
enum class BrowserType(
	val executableNames: List<String>,
	val macosAppPaths: List<String> = emptyList(),
	val windowsProgramFilesSuffixes: List<String> = emptyList(),
	val windowsExecutableNames: List<String> = emptyList(),
	val linuxCommonPaths: List<String> = emptyList(),
) {
	CHROME(
		executableNames = listOf(
			"google-chrome",
			"chromium",
			"chromium-browser",
			"chrome",
			"google-chrome-stable"
		),
		macosAppPaths = listOf(
			"/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
			"/Applications/Chromium.app/Contents/MacOS/Chromium"
		),
		linuxCommonPaths = listOf(
			"/usr/bin/google-chrome",
			"/usr/bin/chromium",
			"/usr/bin/chromium-browser",
			"/snap/bin/chromium",
			"/opt/google/chrome/chrome",
		),
		windowsProgramFilesSuffixes = listOf(
			"Google/Chrome/Application",
			"Google/Chrome Beta/Application",
			"Google/Chrome Canary/Application",
			"Google/Chrome SxS/Application",
		),
		windowsExecutableNames = listOf("chrome.exe"),
	),
	
	BRAVE(
		executableNames = listOf("brave-browser", "brave"),
		macosAppPaths = listOf(
			"/Applications/Brave Browser.app/Contents/MacOS/Brave Browser"
		),
		linuxCommonPaths = listOf(
			"/usr/bin/brave-browser",
			"/usr/bin/brave",
			"/snap/bin/brave",
		),
		windowsProgramFilesSuffixes = listOf(
			"BraveSoftware/Brave-Browser/Application"
		),
		windowsExecutableNames = listOf("brave.exe"),
	),
	
	OPERA(
		executableNames = listOf("opera"),
		macosAppPaths = listOf(
			"/Applications/Opera.app/Contents/MacOS/Opera"
		),
		linuxCommonPaths = listOf(
			"/usr/bin/opera",
			"/usr/local/bin/opera",
		),
		windowsProgramFilesSuffixes = listOf(
			"Opera",
			"Programs/Opera"
		),
		windowsExecutableNames = listOf("opera.exe"),
	),
	
	EDGE(
		executableNames = listOf(
			"microsoft-edge",
			"microsoft-edge-stable",
			"microsoft-edge-beta",
			"microsoft-edge-dev"
		),
		macosAppPaths = listOf(
			"/Applications/Microsoft Edge.app/Contents/MacOS/Microsoft Edge"
		),
		linuxCommonPaths = listOf(
			"/usr/bin/microsoft-edge",
			"/usr/bin/microsoft-edge-stable",
		),
		windowsProgramFilesSuffixes = listOf(
			"Microsoft/Edge/Application"
		),
		windowsExecutableNames = listOf("msedge.exe"),
	);
	
	companion object {
		fun findNextExecutable(): Path? {
			entries.forEach { browserType ->
				browserType.findExecutable()?.let {
					return it
				}
			}
			
			return null
		}
	}
	
	fun findExecutable(): Path? {
		val candidates = mutableListOf<Path>()
		val os = System.getProperty("os.name").lowercase()
		
		// macOS applications
		if (os.contains("mac")) {
			candidates.addAll(macosAppPaths.map { Path(it) })
		}
		// linux common paths
		else if (isPosix()) {
			candidates.addAll(linuxCommonPaths.map { Path(it) })
		} else { // Windows Program Files
			val programFiles = listOfNotNull(
				System.getenv("PROGRAMFILES"),
				System.getenv("PROGRAMFILES(X86)"),
				System.getenv("LOCALAPPDATA"),
				System.getenv("PROGRAMW6432")
			)
			
			for (base in programFiles) {
				for (suffix in windowsProgramFilesSuffixes) {
					for (exe in windowsExecutableNames) {
						candidates.add(Path("$base/$suffix/$exe"))
					}
				}
			}
		}
		
		// search in PATH
		val pathEnv = System.getenv("PATH")
		val paths = pathEnv?.split(File.pathSeparator) ?: emptyList()
		
		for (pathDir in paths) {
			for (exe in executableNames + windowsExecutableNames) {
				candidates.add(Path("$pathDir/$exe"))
			}
		}
		
		// return the shortest path that exists
		return candidates
			.filter { exists(it) }
			.minByOrNull { it.toString().length }
	}
	
	// -- internal
	
	private fun exists(path: Path): Boolean {
		return try {
			val file = File(path.toString())
			
			file.exists() && file.canRead()
		} catch (_: Exception) {
			false
		}
	}
	
	private fun isPosix(): Boolean {
		val os = System.getProperty("os.name").lowercase()
		return os.contains("nix") || os.contains("nux") || os.contains("mac")
	}
}