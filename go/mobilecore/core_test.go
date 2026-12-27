package mobilecore

import "testing"

func TestMobilecoreWrapperVersion(t *testing.T) {
	if ver := CoreVersion(); ver == "" {
		t.Fatal("expected non-empty CoreVersion")
	}
	if IsVPNRunning() {
		t.Fatal("expected IsVPNRunning=false initially")
	}
}
