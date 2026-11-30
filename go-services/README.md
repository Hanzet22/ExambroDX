# Go local module

This directory is reserved for local Go library functionality.

Despite the directory name, this is not a network service and must not start an HTTP listener, daemon, or background server. Use Go only where its standard library provides a concrete benefit.

Before integration, validate the current gomobile/bind support, exported type restrictions, Android build compatibility, and binary-size impact.
