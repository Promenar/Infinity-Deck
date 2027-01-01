// Android CPython 3.14 实验扩展，单遍计算有限实数序列的总体统计量。
#include <Python.h>
#include <math.h>

static PyObject *summarize(PyObject *Py_UNUSED(module), PyObject *source) {
    PyObject *it = PyObject_GetIter(source);
    if (!it) return NULL;

    Py_ssize_t count = 0;
    double minimum = 0, maximum = 0, mean = 0, m2 = 0;
    PyObject *item;
    int status;
    while ((status = PyIter_NextItem(it, &item)) == 1) {
        if (PyBool_Check(item)) {
            Py_DECREF(item);
            PyErr_SetString(PyExc_TypeError, "不接受布尔值");
            goto failed;
        }
        const double x = PyFloat_AsDouble(item);
        Py_DECREF(item);
        if (PyErr_Occurred()) goto failed;
        if (!isfinite(x)) {
            PyErr_SetString(PyExc_ValueError, "样本必须是有限数值");
            goto failed;
        }
        if (count == PY_SSIZE_T_MAX) {
            PyErr_SetString(PyExc_OverflowError, "样本数超出范围");
            goto failed;
        }
        if (count == 0 || x < minimum) minimum = x;
        if (count == 0 || x > maximum) maximum = x;
        // Welford 在线算法，避免平方均值相减在大偏置下的精度损失。
        const double delta = x - mean;
        mean += delta / (double)++count;
        m2 += delta * (x - mean);
        if (!isfinite(mean) || !isfinite(m2)) {
            PyErr_SetString(PyExc_OverflowError, "统计中间值超出双精度范围");
            goto failed;
        }
        if (count % 4096 == 0 && PyErr_CheckSignals() < 0) goto failed;
    }
    Py_DECREF(it);
    if (status < 0) return NULL;
    if (!count) {
        PyErr_SetString(PyExc_ValueError, "至少需要一个样本");
        return NULL;
    }
    return Py_BuildValue("{s:n,s:d,s:d,s:d,s:d}",
                         "count", count, "min", minimum, "max", maximum,
                         "mean", mean, "variance", m2 / (double)count);

failed:
    Py_DECREF(it);
    return NULL;
}

static PyMethodDef methods[] = {
    {"summarize", summarize, METH_O, "单遍返回样本数、极值、均值与总体方差。"},
    {NULL, NULL, 0, NULL}
};

static struct PyModuleDef definition = {
    PyModuleDef_HEAD_INIT,
    .m_name = "infinity_stats",
    .m_size = 0,
    .m_methods = methods,
};

PyMODINIT_FUNC PyInit_infinity_stats(void) {
    return PyModuleDef_Init(&definition);
}
