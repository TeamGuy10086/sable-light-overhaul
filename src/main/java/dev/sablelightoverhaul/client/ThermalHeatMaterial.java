package dev.sablelightoverhaul.client;
public final class ThermalHeatMaterial {private ThermalHeatMaterial(){}public static void mode(int program,int location,int value){ThermalUniforms.integer(program,location,value);}public static void upload(int program,int location,float value){ThermalUniforms.scalar(program,location,value);}}
