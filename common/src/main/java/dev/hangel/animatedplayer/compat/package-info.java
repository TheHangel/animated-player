/**
 * The few rendering types of later versions the mod's model code is written against (matrix stack, vectors,
 * vertex output), implemented for 1.12.2: the model is posed on the CPU and its vertices sent to the Tessellator,
 * under the GL transforms the vanilla entity renderer sets up.
 */
package dev.hangel.animatedplayer.compat;
