# Example incident with delayed notifications
Workers timed out after a dependency changed its retry policy. The team compared trace durations with the client timeout, bounded retries and verified successful delivery. A timeout alone did not establish whether a notification was delivered.
