package p2p.adara.adarabrowsertest

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.awaitApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.io.files.Path
import org.hildan.chrome.devtools.ChromeDP
import org.hildan.chrome.devtools.domains.dom.awaitNodeBySelector
import org.hildan.chrome.devtools.sessions.BrowserSession
import org.hildan.chrome.devtools.sessions.GotoCompletionEvent
import org.hildan.chrome.devtools.sessions.PageSession
import org.hildan.chrome.devtools.sessions.goto
import org.hildan.chrome.devtools.sessions.newPage
import org.hildan.chrome.devtools.sessions.use
import p2p.adara.adarabrowsertest.domain.BrowserType
import p2p.adara.adarabrowsertest.util.NodeClickMethod
import p2p.adara.adarabrowsertest.util.SetTextMethod
import p2p.adara.adarabrowsertest.util.awaitNode
import p2p.adara.adarabrowsertest.util.clickOnNode
import p2p.adara.adarabrowsertest.util.insertText
import p2p.adara.adarabrowsertest.util.querySelectorUponFrame
import p2p.adara.adarabrowsertest.util.setInputText
import p2p.adara.adarabrowsertest.util.setSpinnerSelectionByIndex
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.io.println
import kotlin.use

// https://pixelscan.net/bot-check
// https://pixelscan.net/fingerprint-check

fun main() {
	runBlocking {
		test()
		
		awaitApplication {
			Window(
				onCloseRequest = ::exitApplication,
				title = "AdaraBrowserTest",
			) {
				App()
			}
		}
	}
}

private suspend fun test() {
	val dataDirectory = Path(
		File(
			System.getenv("APPDATA"),
			"adara_browser_test"
		).absolutePath
	)
	
	val executable = BrowserType.findNextExecutable() ?: throw IllegalStateException()
	val arguments = mutableListOf<String>()
	val port = freePort()
	
	arguments.addAll(
		listOf(
			"--remote-allow-origins=*",
			"--no-first-run",
			"--no-service-autorun",
			"--no-default-browser-check",
			"--homepage=about:blank",
			"--no-pings",
			"--password-store=basic",
			"--disable-infobars",
			"--disable-breakpad",
			"--disable-component-update",
			"--disable-backgrounding-occluded-windows",
			"--disable-renderer-backgrounding",
			"--disable-background-networking",
			"--disable-dev-shm-usage",
			"--disable-features=IsolateOrigins,DisableLoadExtensionCommandLineSwitch,site-per-process",
			"--disable-session-crashed-bubble",
			"--disable-search-engine-choice-screen"
		)
	)
	
	arguments.add("--user-data-dir=${dataDirectory}")
	arguments.add("--remote-debugging-host=127.0.0.1")
	arguments.add("--remote-debugging-port=$port")
	arguments.add("about:blank")
	
	val process = withContext(Dispatchers.IO) {
		val command = listOf(executable.toString()) + arguments
		val builder = ProcessBuilder(command)
		
		builder.redirectInput(ProcessBuilder.Redirect.PIPE)
		builder.redirectOutput(ProcessBuilder.Redirect.PIPE)
		builder.redirectError(ProcessBuilder.Redirect.PIPE)
		
		if (isPosix()) {
			builder.redirectErrorStream(false)
		}
		
		builder.start()
	}
	
	delay(1_200)
	
	ChromeDP.connect("http://localhost:$port").use { browserSession ->
		browserSession.newPage().use { pageSession ->
			banesco(browserSession, pageSession)
			
			// goto() navigates the current page to the URL and awaits the 'load' event by default
//			pageSession.goto("http://example.com")
			
			// This page session has access to many useful protocol domains (e.g. dom, page...)
//			val doc = pageSession.dom.getDocument().root
//			val base64Img = pageSession.page.captureScreenshot {
//				format = ScreenshotFormat.jpeg
//				quality = 80
//			}
			
			delay(50000)
		} // automatically closes the pageSession
	} // automatically closes the browserSession
	
	println("Browser process started with PID: ${process?.pid()}")
}

private suspend fun banesco(browser: BrowserSession, page: PageSession) {
	page.goto("https://www.banesconline.com/Mantis/WebSite/login.aspx") {
		waitFor(GotoCompletionEvent.Load)
	}
	
	browser.target.getTargets().targetInfos.forEach { target ->
		if (target.url == "about:blank") {
			browser.target.closeTarget(target.targetId)
		}
	}
	
	// -- username
	
	page.setInputText(
		text = "adrianosr",
		nodeId = page.dom.awaitNode(selector = "#txtUsuario") {
			frameSelector = "#ctl00_cp_frmAplicacion"
		}
	)
	
	page.clickOnNode(
		nodeId = page.dom.awaitNode(selector = "#bAceptar") {
			frameSelector = "#ctl00_cp_frmAplicacion"
		}
	)
	
	// -- password
	
	page.setInputText(
		text = "%28%02devadsr",
		nodeId = page.dom.awaitNode(selector = "#txtClave") {
			frameSelector = "#ctl00_cp_frmAplicacion"
		}
	)
	
	page.clickOnNode(
		nodeId = page.dom.awaitNode(selector = "#bAceptar") {
			frameSelector = "#ctl00_cp_frmAplicacion"
		}
	)
	
	// -- go to pago movil
	
	delay(3_000)
	
	page.goto("https://www.banesconline.com/Mantis/WebSite/aplicacion.aspx?opc=24") {
		waitFor(GotoCompletionEvent.Load)
	}
	
	println(">>>>>>>>>>>>>>>>>>> 0")
	
	// -- operator
	
	val operatorCode = "0412"
	page.setSpinnerSelectionByIndex(
		nodeId = page.dom.awaitNode(selector = "#pref") {
			frameSelector = "#ctl00_cp_frmAplicacion"
		},
		
		index = when (operatorCode) {
			"0416" -> 0
			"0426" -> 1
			"0414" -> 2
			"0424" -> 3
			"0412" -> 4
			"0422" -> 5
			
			else -> throw IllegalArgumentException()
		}
	)
	
	println(">>>>>>>>>>>>>>>>>>> 1")
	
	// -- phone number
	page.setInputText(
		nodeId = page.dom.awaitNode(selector = "#tel") {
			frameSelector = "#ctl00_cp_frmAplicacion"
		},
		text = "2409611"
	)
	
	println(">>>>>>>>>>>>>>>>>>> 2")
	
	// -- id type
	page.setSpinnerSelectionByIndex(
		nodeId = page.dom.awaitNode(selector = "#NacCli") {
			frameSelector = "#ctl00_cp_frmAplicacion"
		},
		index = 0
	)
	
	println(">>>>>>>>>>>>>>>>>>> 3")
	
	// -- id
	page.setInputText(
		nodeId = page.dom.awaitNode(selector = "#ced") {
			frameSelector = "#ctl00_cp_frmAplicacion"
		},
		
		text = "28273544",
		method = SetTextMethod.SCRIPT
	)
	
	println(">>>>>>>>>>>>>>>>>>> 4")
	
	// -- bank
	page.setSpinnerSelectionByIndex(
		nodeId = page.dom.awaitNode(selector = "#banco") {
			frameSelector = "#ctl00_cp_frmAplicacion"
		},
		index = 14
	)
	
	println(">>>>>>>>>>>>>>>>>>> 5")
	
	// -- amount
	val amountNode = page.dom.awaitNode(selector = "#monto") {
		frameSelector = "#ctl00_cp_frmAplicacion"
	}
	
	page.dom.focus { nodeId = amountNode }
	page.setInputText(
		nodeId = amountNode,
		text = "1,00",
		method = SetTextMethod.SCRIPT
	)
	
	// -- concept
	page.setInputText(
		nodeId = page.dom.awaitNode(selector = "#concepto") {
			frameSelector = "#ctl00_cp_frmAplicacion"
		},
		text = "pago"
	)
	
	println(">>>>>>>>>>>>>>>>>>> 6")
	
	// -- ok
	page.clickOnNode(
		method = NodeClickMethod.SCRIPT,
		nodeId = page.dom.awaitNode(selector = "#Duplicidad") {
			frameSelector = "#ctl00_cp_frmAplicacion"
		}
	)
	
	println(">>>>>>>>>>>>>>>>>>> 7")
	
	// -- confirm
	delay(1_500) // the website seems to enforce a wait here for the button to work
	page.clickOnNode(
		method = NodeClickMethod.SCRIPT,
		nodeId = page.dom.awaitNode(selector = "#butonPago") {
			frameSelector = "#ctl00_cp_frmAplicacion"
		}
	)
	
	println(">>>>>>>>>>>>>>>>>>> 8")
}

private fun freePort(): Int {
	ServerSocket(0, 5, InetAddress.getByName("127.0.0.1")).use { socket ->
		return socket.localPort
	}
}

private fun isPosix(): Boolean {
	val os = System.getProperty("os.name").lowercase()
	return os.contains("nix") || os.contains("nux") || os.contains("mac")
}