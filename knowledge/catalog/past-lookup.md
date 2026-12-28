# Example incident with stale catalog entries
A lookup failed after a record was removed. A trace showed the cache still contained a reference to the old record. The team invalidated that entry and checked misses. Verify the current request and cache state before applying that explanation to a new incident.
