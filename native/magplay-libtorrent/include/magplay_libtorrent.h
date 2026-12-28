#ifndef MAGPLAY_LIBTORRENT_H
#define MAGPLAY_LIBTORRENT_H

#include <stdbool.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

char* magplay_engine_start(const char* download_dir, const char* trackers_json, const char* config_json);
void magplay_engine_update_limits(const char* limits_json);
void magplay_engine_stop(void);
uint16_t magplay_engine_port(void);
char* magplay_probe_trackers(const char* request_json);
char* magplay_reannounce(const char* request_json);
bool magplay_notify_network_changed(void);
char* magplay_diagnose_network(void);
void magplay_free_string(char* ptr);

#ifdef __cplusplus
}
#endif

#endif // MAGPLAY_LIBTORRENT_H
