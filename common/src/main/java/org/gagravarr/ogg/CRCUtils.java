/*
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.gagravarr.ogg;

public class CRCUtils {
    protected static final int CRC_POLYNOMIAL = 0x04c11db7;
    private static final int[][] CRC_TABLE = new int[4][256];

    static {
        int crc;
        for(int i=0; i<256; i++) {
            crc = i << 24;
            for(int j=0; j<8; j++) {
                if( (crc & 0x80000000) != 0 ) {
                    crc = ((crc << 1) ^ CRC_POLYNOMIAL);
                } else {
                    crc <<= 1;
                }
            }
            CRC_TABLE[0][i] = crc;
        }
        for (int position = 1; position < CRC_TABLE.length; position++) {
            for (int i = 0; i < 256; i++) {
                int prior = CRC_TABLE[position - 1][i];
                CRC_TABLE[position][i] = (prior << 8) ^ CRC_TABLE[0][prior >>> 24];
            }
        }
    }

    public static int getCRC(byte[] data) {
        return getCRC(data, 0);
    }
    public static int getCRC(byte[] data, int previous) {
        int crc = previous;
        int i = 0;
        // Fold four big-endian bytes at once, preserving the Ogg polynomial and seed.
        for (; i <= data.length - 4; i += 4) {
            crc = CRC_TABLE[3][(crc >>> 24) ^ (data[i] & 0xff)]
                    ^ CRC_TABLE[2][((crc >>> 16) & 0xff) ^ (data[i + 1] & 0xff)]
                    ^ CRC_TABLE[1][((crc >>> 8) & 0xff) ^ (data[i + 2] & 0xff)]
                    ^ CRC_TABLE[0][(crc & 0xff) ^ (data[i + 3] & 0xff)];
        }
        for (; i < data.length; i++) {
            crc = (crc << 8) ^ CRC_TABLE[0][(crc >>> 24) ^ (data[i] & 0xff)];
        }

        return crc;
    }
}
