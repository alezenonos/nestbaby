package android.print

import java.util.concurrent.BlockingQueue
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/** What a [PrintDocumentAdapter] answers. In Android's own package, as only it may make these callbacks. */
class PrintAnswers {
    private val answers: BlockingQueue<String> = LinkedBlockingQueue()

    /** The next answer, or null when none comes. */
    fun next(seconds: Long = 60): String? = answers.poll(seconds, TimeUnit.SECONDS)

    val layout =
        object : PrintDocumentAdapter.LayoutResultCallback() {
            override fun onLayoutFinished(
                info: PrintDocumentInfo,
                changed: Boolean,
            ) = say("laid out ${info.pageCount} pages, changed $changed")

            override fun onLayoutFailed(error: CharSequence?) = say("failed")

            override fun onLayoutCancelled() = say("cancelled")
        }

    val write =
        object : PrintDocumentAdapter.WriteResultCallback() {
            override fun onWriteFinished(pages: Array<out PageRange>) = say("wrote ${pages.toList()}")

            override fun onWriteFailed(error: CharSequence?) = say("failed")

            override fun onWriteCancelled() = say("cancelled")
        }

    private fun say(answer: String) {
        answers.add(answer)
    }
}
