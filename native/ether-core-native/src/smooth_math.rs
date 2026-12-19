//! Smooth \(C^\infty\) mathematical primitives shared across native Rust kernels.

#[inline(always)]
pub(crate) fn sigmoid(x: f64, x0: f64, scale: f64) -> f64 {
    let z = -((x - x0) / scale.max(1e-12));
    if z > 40.0 {
        0.0
    } else if z < -40.0 {
        1.0
    } else {
        1.0 / (1.0 + z.exp())
    }
}

#[inline(always)]
pub(crate) fn softmax(a: f64, b: f64, sharpness: f64) -> f64 {
    let k = sharpness.max(1e-12);
    let m = a.max(b);
    let diff = -k * (a - b).abs();
    if diff < -40.0 {
        m
    } else {
        m + (1.0 + diff.exp()).ln() / k
    }
}

#[inline(always)]
pub(crate) fn softmin(a: f64, b: f64, sharpness: f64) -> f64 {
    -softmax(-a, -b, sharpness)
}
