# Downstream deadline timeout
For a TimeoutException, compare dependency latency percentiles with the configured request deadline. Check whether DNS, connection establishment or the remote operation exhausted the budget. Confirm delivery status before retrying. Look for a shared idempotency key to avoid duplicate notifications.
