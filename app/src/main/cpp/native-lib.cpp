#include <jni.h>
#include <cmath>

static constexpr double PI = 3.14159265358979323846;
static double rad(double d) { return d * PI / 180.0; }
static double clampLat(double v) { return v < -90.0 ? -90.0 : (v > 90.0 ? 90.0 : v); }
static double normLon(double v) {
    while (v < -180.0) v += 360.0;
    while (v > 180.0) v -= 360.0;
    return v;
}

extern "C" JNIEXPORT jdouble JNICALL
Java_com_vigia_cuaderno_NativeCore_distanceKm(JNIEnv*, jobject, jdouble a, jdouble b, jdouble c, jdouble d) {
    const double lat1 = rad(clampLat(a)), lat2 = rad(clampLat(c));
    const double dLat = lat2 - lat1, dLon = rad(normLon(d - b));
    const double h = std::sin(dLat/2)*std::sin(dLat/2) +
        std::cos(lat1)*std::cos(lat2)*std::sin(dLon/2)*std::sin(dLon/2);
    return 6371.0088 * 2.0 * std::asin(std::sqrt(std::fmax(0.0, std::fmin(1.0, h))));
}

extern "C" JNIEXPORT jdouble JNICALL
Java_com_vigia_cuaderno_NativeCore_bearingDegrees(JNIEnv*, jobject, jdouble a, jdouble b, jdouble c, jdouble d) {
    const double lat1 = rad(clampLat(a)), lat2 = rad(clampLat(c));
    const double dLon = rad(normLon(d - b));
    const double y = std::sin(dLon) * std::cos(lat2);
    const double x = std::cos(lat1)*std::sin(lat2) - std::sin(lat1)*std::cos(lat2)*std::cos(dLon);
    double result = std::atan2(y, x) * 180.0 / PI;
    return std::fmod(result + 360.0, 360.0);
}
