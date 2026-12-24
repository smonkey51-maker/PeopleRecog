"""Porta il modello dell'età da 345 a circa 89 MB (pesi a 8 bit)."""
import sys

from onnxruntime.quantization import QuantType, quantize_dynamic

quantize_dynamic(sys.argv[1], sys.argv[2], weight_type=QuantType.QInt8, op_types_to_quantize=["MatMul", "Gemm"])
