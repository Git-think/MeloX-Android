#!/usr/bin/env python3
"""Export the generic BeatNet model to ONNX from the pinned upstream weights."""
import argparse
import hashlib
import io
import zipfile

import numpy as np
import onnx
from onnx import TensorProto, helper, numpy_helper

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('weights', type=argparse.FileType('rb'))
parser.add_argument('output')
args = parser.parse_args()
weights = args.weights.read()
if hashlib.sha256(weights).hexdigest() != '619091bc317ca3e83b45591d46f6de3d5a41588bcb39fe9fe7be30cffa6aca84':
    parser.error('expected upstream BeatNet model_1_weights.pt')
archive = zipfile.ZipFile(io.BytesIO(weights))


def storage(index):
    return np.frombuffer(archive.read(f'archive/data/{index}'), dtype='<f4')


initializers = []
nodes = []


def tensor(name, data):
    initializers.append(numpy_helper.from_array(np.ascontiguousarray(data), name))
    return name


def node(op, output, *inputs, **attributes):
    nodes.append(helper.make_node(op, inputs, [output], **attributes))
    return output


x = node('Reshape', 'conv_input', 'features', tensor('conv_shape', [1600, 1, 272]))
x = node('Conv', 'convolved', x, tensor('conv_weights', storage(0).reshape(2, 1, 10)), tensor('conv_bias', storage(1)))
x = node('Relu', 'positive', x)
x = node('MaxPool', 'pooled', x, kernel_shape=[2], strides=[2])
x = node('Reshape', 'flattened', x, tensor('flatten_shape', [1600, 262]))
x = node('Gemm', 'projected', x, tensor('project_weights', storage(2).reshape(150, 262)), tensor('project_bias', storage(3)), transB=1)
x = node('Reshape', 'sequence', x, tensor('sequence_shape', [1600, 1, 150]))

# PyTorch packs gates as [input, forget, cell, output].
# ONNX expects [input, output, forget, cell].
lstm = storage(4)
for layer in range(2):
    start = layer * 180000
    bias_start = 360000 + layer * 1200
    order = [0, 3, 1, 2]
    w = lstm[start:start + 90000].reshape(4, 150, 150)[order].reshape(1, 600, 150)
    r = lstm[start + 90000:start + 180000].reshape(4, 150, 150)[order].reshape(1, 600, 150)
    b = lstm[bias_start:bias_start + 1200].reshape(2, 4, 150)[:, order].reshape(1, 1200)
    x = node('LSTM', f'recurrent_{layer}', x, tensor(f'W{layer}', w), tensor(f'R{layer}', r), tensor(f'B{layer}', b), hidden_size=150)
    x = node('Squeeze', f'hidden_{layer}', x, tensor(f'axes_{layer}', [1]))
x = node('Reshape', 'frames', x, tensor('frame_shape', [1600, 150]))
x = node('Gemm', 'logits', x, tensor('class_weights', storage(5).reshape(3, 150)), tensor('class_bias', storage(6)), transB=1)
x = node('Softmax', 'probabilities', x, axis=1)
x = node('Slice', 'beat_and_downbeat', x, tensor('starts', [0]), tensor('ends', [2]), tensor('slice_axes', [1]))
node('Reshape', 'activations', x, tensor('output_shape', [1, 1600, 2]))

model = helper.make_model(helper.make_graph(nodes, 'BeatNet', [
    helper.make_tensor_value_info('features', TensorProto.FLOAT, [1, 1600, 272]),
], [helper.make_tensor_value_info('activations', TensorProto.FLOAT, [1, 1600, 2])], initializers),
    opset_imports=[helper.make_opsetid('', 17)], ir_version=8)
model.doc_string = 'BeatNet generic model by Mojtaba Heydari, CC BY 4.0. Converted to ONNX.'
onnx.checker.check_model(model)
onnx.save(model, args.output)
