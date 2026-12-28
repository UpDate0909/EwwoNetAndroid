package mobilecore

import core "ewwonet/pkg/mobilecore"

// SocketProtector wraps Android VpnService.protect(fd) so physical outbound sockets
// opened by the Go core bypass the active Android VPN interface cleanly.
type SocketProtector interface {
	Protect(fd int32) bool
}

type protectorAdapter struct {
	p SocketProtector
}

func (a protectorAdapter) Protect(fd int32) bool {
	if a.p == nil {
		return true
	}
	return a.p.Protect(fd)
}

// InitCore initializes the EwwoNet Go engine inside workDir (Android context.filesDir)
// and starts background subscription warmup cleanly.
func InitCore(workDir string) error {
	return core.InitCore(workDir)
}

// StartVPNWithFD attaches exclusively to a detached Android VpnService TUN descriptor
// and starts routing device traffic through gVisor + EwwoNet Router.
func StartVPNWithFD(tunFD int32, mtu int32, protector SocketProtector) error {
	if protector == nil {
		return core.StartVPNWithFD(tunFD, mtu, nil)
	}
	return core.StartVPNWithFD(tunFD, mtu, protectorAdapter{p: protector})
}

// StopVPN stops TUN packet forwarding while keeping the verified proxy pool warm.
func StopVPN() error {
	return core.StopVPN()
}

// IsVPNRunning reports whether the Android TUN session is active.
func IsVPNRunning() bool {
	return core.IsVPNRunning()
}

// StopCore gracefully tears down the Android VPN, router, warmup workers, and logs.
func StopCore() error {
	return core.StopCore()
}

// CoreVersion returns the active EwwoNet Go core version string.
func CoreVersion() string {
	return core.CoreVersion()
}

// InvokeAPI dispatches a virtual HTTP request against EwwoNet's in-process web handler.
func InvokeAPI(method, path, jsonBody string) (string, error) {
	return core.InvokeAPI(method, path, jsonBody)
}

// ProxyAddr returns the active local mixed HTTP/SOCKS5 listener address (e.g. "127.0.0.1:41234").
func ProxyAddr() string {
	return core.ProxyAddr()
}

// GetStatusJSON returns the live Zero-Mock EwwoNet status payload as JSON.
func GetStatusJSON() (string, error) {
	return core.GetStatusJSON()
}

// GetLogsJSON returns recent diagnostic log entries as JSON.
func GetLogsJSON() (string, error) {
	return core.GetLogsJSON()
}

// TriggerScan runs an on-demand proxy scan/warmup cycle.
func TriggerScan() (string, error) {
	return core.TriggerScan()
}

// GetCustomProxiesJSON returns user-added custom proxies and their health metadata.
func GetCustomProxiesJSON() (string, error) {
	return core.GetCustomProxiesJSON()
}

// AddCustomProxies parses and adds one or more custom proxy URIs.
func AddCustomProxies(rawText string) (string, error) {
	return core.AddCustomProxies(rawText)
}

// RemoveCustomProxy removes a custom proxy by key or URL.
func RemoveCustomProxy(target string) (string, error) {
	return core.RemoveCustomProxy(target)
}

// SelectCountry sets the preferred exit country ISO code (or "" for priority auto-routing).
func SelectCountry(countryCode string) (string, error) {
	return core.SelectCountry(countryCode)
}

// ToggleSetting toggles a named EwwoNet routing feature flag.
func ToggleSetting(feature string) (string, error) {
	return core.ToggleSetting(feature)
}

// SetSetting sets an explicit boolean state on a named EwwoNet routing feature flag.
func SetSetting(feature string, enabled bool) (string, error) {
	return core.SetSetting(feature, enabled)
}

// GetSourcesJSON returns subscription feed URLs and verified node yield counters.
func GetSourcesJSON() (string, error) {
	return core.GetSourcesJSON()
}

// GetDNSHealthJSON returns live DoH & SmartDNS health measurements.
func GetDNSHealthJSON() (string, error) {
	return core.GetDNSHealthJSON()
}

// TriggerUpdateCheck triggers an in-core Android APK check and download against the EwwoNet site.
func TriggerUpdateCheck(async bool) (string, error) {
	return core.TriggerUpdateCheck(async)
}

// VerifiedUpdateFilePath re-verifies the downloaded APK on disk (size, ZIP/AndroidManifest, SHA-256)
// and returns its absolute file path when ready to install.
func VerifiedUpdateFilePath() (string, error) {
	return core.VerifiedUpdateFilePath()
}
