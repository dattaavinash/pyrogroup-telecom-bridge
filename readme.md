# Telecom Bridge Gateway

## Update

Enhanced implementation to use binary Diameter protocol messaging instead of text framing.

Implemented:
- 20-byte Diameter header encoding/decoding
- Binary TCP transport
- Hop-by-Hop request correlation
- CCR / CCA
- CER / CEA
- DWR / DWA
- AVP framing with padding

## Stack
Java 19, Spring Boot 3, JMeter

## Features
- Async REST to Diameter bridge
- Persistent TCP connection
- CCR/CCA simulation
- Watchdog
- Load test artifacts
- PCAP trace included

## Run
1. Start Simulator
2. Start Gateway
3. Open Swagger
4. POST /api/v1/charge