.PHONY: build test demo cli clean

PORT ?= 8484

build:
	gradle build --no-daemon

test:
	gradle test --no-daemon

demo:
	gradle run --no-daemon --args="serve --port $(PORT) --demo"

cli:
	gradle run --no-daemon --args="diff --demo"

clean:
	gradle clean --no-daemon
