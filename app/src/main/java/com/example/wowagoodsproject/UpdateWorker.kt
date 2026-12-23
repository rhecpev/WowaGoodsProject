package com.example.wowagoodsproject

import com.example.wowagoodsproject.i18n.tr

import android.content.Context
import android.widget.Toast
import com.example.wowagoodsproject.component.AppToast
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class UpdateWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            android.util.Log.d("UpdateWorker", "Worker 시작")
            val total = UpdateManager.runFullUpdate()
            android.util.Log.d("UpdateWorker", "Worker 완료")

            val msg = if (total > 0) tr(R.string.worker_done, total)
            else tr(R.string.worker_latest)
            showToast(msg)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.d("UpdateWorker", "Worker 에러: ${e.message}")
            if (runAttemptCount < 5) {
                showToast(tr(R.string.worker_retry))
                Result.retry()
            } else {
                android.util.Log.d("UpdateWorker", "5회 재시도 초과, 포기")
                showToast(tr(R.string.worker_failed))
                Result.failure()
            }
        }
    }

    private suspend fun showToast(msg: String) = withContext(Dispatchers.Main) {
        AppToast.makeText(applicationContext, msg, Toast.LENGTH_SHORT).show()
    }
}
