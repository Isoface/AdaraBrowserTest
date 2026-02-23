package p2p.adara.adarabrowsertest.util

import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import org.hildan.chrome.devtools.domains.dom.CssSelector
import org.hildan.chrome.devtools.domains.dom.DOMDomain
import org.hildan.chrome.devtools.domains.dom.NodeId
import org.hildan.chrome.devtools.domains.dom.findNodeBySelector
import org.hildan.chrome.devtools.domains.dom.getDocumentRootNodeId
import p2p.adara.adarabrowsertest.domain.exception.NodeNotFoundException
import p2p.adara.adarabrowsertest.domain.exception.NodeWaitTimeoutException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * @param nodeId ID of the node to query upon (null for root node).
 * @param frameSelector Selector of the frame that hosts the node (if applicable)
 *
 * @author AdrianSR / 23/2/2026 / 6:29 p. m.
 */
data class NodeWait(
	val selector: CssSelector,
	val timeout: Duration = 10.seconds,
	val pollingPeriod: Duration = 200.milliseconds,
	val nodeId: NodeId? = null,
	val frameSelector: CssSelector? = null
) {
	
	/**
	 * @author AdrianSR / 23/2/2026 / 6:34 p. m.
	 */
	class Builder(
		val selector: CssSelector
	) {
		var timeout: Duration = 10.seconds
		var pollingPeriod: Duration = 200.milliseconds
		
		/**
		 * ID of the node to query upon.
		 */
		var nodeId: NodeId? = null
		
		/**
		 * Selector of the frame that hosts the node (if applicable)
		 */
		var frameSelector: CssSelector? = null
		
		fun build(): NodeWait = NodeWait(
			selector = selector,
			timeout = timeout,
			pollingPeriod = pollingPeriod,
			nodeId = nodeId,
			frameSelector = frameSelector
		)
	}
}

// -- waiting

@Throws(NodeWaitTimeoutException::class)
suspend fun DOMDomain.awaitNode(wait: NodeWait): NodeId {
	val node = withTimeoutOrNull<NodeId?>(wait.timeout) {
		var result: NodeId?
		
		while (true) {
			result = if (wait.frameSelector != null) {
				try {
					querySelectorUponFrame(
						frameSelector = wait.frameSelector,
						selector = wait.selector
					)
				} catch (_: NodeNotFoundException) {
					null // not found
				}
			} else if (wait.nodeId != null) {
				querySelector(
					nodeId = wait.nodeId,
					selector = wait.selector
				).nodeId.takeIf { it != 0 }
			} else {
				findNodeBySelector(wait.selector)
			}
			
			if (result != null) {
				break
			} else {
				delay(wait.pollingPeriod)
			}
		}
		
		result
	}
	
	return node.takeIf { it != 0 } ?: throw NodeWaitTimeoutException()
}

@Throws(NodeWaitTimeoutException::class)
suspend fun DOMDomain.awaitNode(
	selector: CssSelector,
	optionalArgs: NodeWait.Builder.() -> Unit = {}
): NodeId {
	return awaitNode(NodeWait.Builder(selector).apply(optionalArgs).build())
}

// -- querying

/**
 * @throws NodeNotFoundException if the document of the frame was not found.
 */
@Throws(NodeNotFoundException::class)
suspend fun DOMDomain.querySelectorUponFrame(
	frameSelector: CssSelector,
	selector: CssSelector
): NodeId {
	return querySelector(
		nodeId = queryFrameDocument(frameSelector),
		selector = selector
	).nodeId.takeIf { it != 0 } ?: throw NodeNotFoundException()
}

/**
 * @throws NodeNotFoundException if the document of the frame was not found.
 */
@Throws(NodeNotFoundException::class)
suspend fun DOMDomain.querySelectorAllUponFrame(
	frameSelector: CssSelector,
	selector: CssSelector
): List<NodeId> {
	return querySelectorAll(
		nodeId = queryFrameDocument(frameSelector),
		selector = selector
	).nodeIds
}

@Throws(NodeNotFoundException::class)
private suspend fun DOMDomain.queryFrameDocument(
	frameSelector: CssSelector
): NodeId {
	val frame = querySelectorAll(
		nodeId = getDocumentRootNodeId(),
		selector = frameSelector
	).nodeIds.firstOrNull() ?: throw NodeNotFoundException()
	
	return describeNode {
		nodeId = frame
	}.node.contentDocument?.nodeId?.takeIf { it != 0 } ?: throw NodeNotFoundException()
}