package com.mahghuuuls.statusworks.api.client;

/**
 * Tells one instance from another, with {@code equals} and {@code hashCode}: two marks of one definition have
 * different handles, and each keeps its own while it exists. A mark that ended and was placed again on the same
 * participant has the same handle. It says nothing about the participant, and it is not for saving: use it during one
 * connection only.
 *
 * @since 1.6.0
 */
public interface EntryHandle {
}
