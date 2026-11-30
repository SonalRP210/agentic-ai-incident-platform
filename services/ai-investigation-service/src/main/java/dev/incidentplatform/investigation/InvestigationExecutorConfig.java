package dev.incidentplatform.investigation;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class InvestigationExecutorConfig {

    /**
     * Fixed pool + bounded queue. The default AbortPolicy throws RejectedExecutionException when full,
     * which {@link InvestigationService} turns into 429. Platform threads are fine at this size.
     */
    @Bean(destroyMethod = "shutdownNow")
    ThreadPoolExecutor investigationExecutor(ExecutorProperties props) {
        AtomicInteger n = new AtomicInteger();
        ThreadFactory tf = r -> {
            Thread t = new Thread(r, "investigation-" + n.incrementAndGet());
            t.setDaemon(true);
            return t;
        };
        return new ThreadPoolExecutor(props.concurrency(), props.concurrency(), 0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(props.queueCapacity()), tf);
    }
}
