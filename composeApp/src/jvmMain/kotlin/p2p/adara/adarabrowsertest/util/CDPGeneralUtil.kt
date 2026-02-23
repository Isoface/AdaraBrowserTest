package p2p.adara.adarabrowsertest.util

import kotlinx.serialization.json.jsonPrimitive
import org.hildan.chrome.devtools.domains.dom.NodeId
import org.hildan.chrome.devtools.domains.dom.getBoxModel
import org.hildan.chrome.devtools.domains.input.dispatchMouseClick
import org.hildan.chrome.devtools.domains.runtime.CallArgument
import org.hildan.chrome.devtools.protocol.ExperimentalChromeApi
import org.hildan.chrome.devtools.targets.PageTarget

/**
 * @author AdrianSR / 23/2/2026 / 6:06 p. m.
 */
enum class SetTextMethod {
	CDP,
	SCRIPT
}

/**
 * @author AdrianSR / 23/2/2026 / 5:31 p. m.
 */
enum class NodeClickMethod {
	CDP,
	SCRIPT
}

// -- setting text

suspend fun PageTarget.setInputText(
	nodeId: NodeId,
	text: String,
	method: SetTextMethod = SetTextMethod.CDP
): Boolean {
	return when (method) {
		SetTextMethod.CDP -> {
			dom.setAttributeValue(nodeId = nodeId, "value", text)
			true
		}
		
		SetTextMethod.SCRIPT -> {
			callFunctionOnNode(
				nodeId = nodeId,
				functionDeclaration = """
                function() {
                    if (!this || !this.isConnected) {
                        // throw new Error('Element is detached from DOM');
						return 'false';
                    }
					
                    this.value = '$text';
					this.dispatchEvent(new Event('input', { bubbles: true }));
					this.dispatchEvent(new Event('change', { bubbles: true }));
					return 'true';
                }
            """.trimIndent()
			)
		}
	}
}

// -- inserting text

@ExperimentalChromeApi
suspend fun PageTarget.insertText(
	nodeId: NodeId,
	text: String
) {
	// NOTE: kdriver here uses a script instead of a CDP command,
	//       to gain focus on the node, so if for some reason this
	//       function is actually needed (hope it's never needed),
	//       then we might as well consider and test that
	dom.focus { this.nodeId = nodeId }
	input.insertText(text)
}

// -- clicking

/**
 * Clicks on the node denoted by the specified node id.
 *
 * *Note that this function returning true doesn't necessarily mean that
 * the click was actually performed since there isn't really a way
 * to tell, so be aware.*
 *
 * @return false if no node by the given id was found.
 */
suspend fun PageTarget.clickOnNode(
	nodeId: NodeId,
	method: NodeClickMethod = NodeClickMethod.CDP
): Boolean {
	return when (method) {
		NodeClickMethod.CDP -> {
			val bounds = dom.getBoxModel(nodeId = nodeId)
			
//			fun middle(start: Double, end: Double) = start + (end - start) / 2
//			val x = middle(start = bounds.content[4], end = bounds.content[0])
//			val y = middle(start = bounds.content[5], end = bounds.content[1])

			val x = (bounds.content[0] + bounds.content[2]) / 2
			val y = (bounds.content[1] + bounds.content[3]) / 2
			
			input.dispatchMouseClick(x = x, y = y)
			true
		}
		
		NodeClickMethod.SCRIPT -> {
			callFunctionOnNode(
				nodeId = nodeId,
				functionDeclaration = """
                function() {
                    if (!this || !this.isConnected) {
                        // throw new Error('Element is detached from DOM');
						return 'false';
                    }
					
                    this.click();
					return 'true';
                }
            """.trimIndent()
			)
		}
	}
}

// -- spinner

suspend fun PageTarget.setSpinnerSelectionByIndex(
	nodeId: NodeId,
	index: Int
): Boolean {
	return callFunctionOnNode(
		nodeId = nodeId,
		functionDeclaration = """
                function() {
                    if (!this || !this.isConnected) {
                        // throw new Error('Element is detached from DOM');
						return 'false';
                    }
					
                    this.selectedIndex = $index;
					this.dispatchEvent(new Event('change', { bubbles: true }));
					return 'true';
                }
            """.trimIndent()
	)
}

// -- script

suspend fun PageTarget.callFunctionOnNode(
	functionDeclaration: String,
	nodeId: NodeId,
	awaitPromise: Boolean = true
): Boolean {
	val remoteObject = dom.resolveNode {
		// NOTE: kdriver here uses "backendNodeId" instead of "nodeId",
		//       so if this code doesn't work at some point, might as
		//       well consider and test that
		this.nodeId = nodeId
	}.`object`
	
	val result = runtime.callFunctionOn(
		functionDeclaration = functionDeclaration
	) {
		objectId = remoteObject.objectId
		arguments = listOf(
			CallArgument(
				objectId = remoteObject.objectId
			)
		)
		
		returnByValue = true
		userGesture = true
		this.awaitPromise = awaitPromise
	}
	
	// NOTE: this last line for returning the result is not really tested,
	//       so if this results in an exception, it's actually expected so
	//       not a big deal, just fix it quickly
	return result.result.value?.jsonPrimitive?.content?.toBoolean() == true
}